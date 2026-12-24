package com.sobrou.app.data.backup

import android.net.Uri
import androidx.core.net.toUri
import android.content.Intent
import android.provider.DocumentsContract
import android.util.Base64
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.local.*
import com.sobrou.app.data.preferences.*
import java.io.*
import java.security.SecureRandom
import java.time.*
import javax.crypto.*
import javax.crypto.spec.*
import kotlinx.coroutines.flow.first

internal object Archive {
    private const val LIMIT = 16 * 1024 * 1024
    private val header = "SOBROU01".toByteArray()
    private fun random(n: Int) = ByteArray(n).also { SecureRandom().nextBytes(it) }
    val directory = stringPreferencesKey("weekly_folder")
    private val wrapped = stringPreferencesKey("weekly_key")
    val last = longPreferencesKey("backup_time")
    val failed = booleanPreferencesKey("backup_failed")

    // O formato portátil também precisa abrir no Android 7.
    private fun derive(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, 1300000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
    }

    private fun encrypt(data: ByteArray, key: ByteArray, prefix: ByteArray): ByteArray {
        val nonce = random(12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(prefix)
        return prefix + nonce + cipher.doFinal(data)
    }

    private fun decrypt(data: ByteArray, key: ByteArray, offset: Int): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, data, offset, 12))
        cipher.updateAAD(data, 0, offset)
        return cipher.doFinal(data, offset + 12, data.size - offset - 12)
    }

    fun material(password: CharArray): ByteArray {
        require(password.size in 12..128)
        val salt = random(16)
        return salt + derive(password, salt)
    }

    fun seal(data: ByteArray, material: ByteArray): ByteArray {
        require(data.size <= LIMIT - 52 && material.size == 48)
        return encrypt(data, material.copyOfRange(16, 48), header + material.copyOf(16))
    }

    fun open(data: ByteArray, password: CharArray): ByteArray {
        require(data.size in 52..LIMIT && data.copyOf(8).contentEquals(header))
        val key = derive(password, data.copyOfRange(8, 24))
        return try { decrypt(data, key, 24) } finally { key.fill(0) }
    }

    private fun DataOutputStream.text(value: String?) {
        val bytes = value?.toByteArray()
        require(bytes == null || bytes.size <= 1048576)
        writeInt(bytes?.size ?: -1)
        if (bytes != null) write(bytes)
        require(size() <= LIMIT)
    }

    private fun DataInputStream.text(): String? {
        val length = readInt()
        if (length == -1) return null
        require(length in 0..minOf(available(), 1048576))
        return ByteArray(length).also { readFully(it) }.toString(Charsets.UTF_8)
    }

    suspend fun snapshot(app: SobrouApplication): ByteArray {
        val db = app.database
        val dao = db.dao()
        val favorites = app.preferences.favorites.first().toSet()
        val fallback = app.preferences.currency.first()
        return db.withTransaction {
            val bytes = ByteArrayOutputStream()
            with(DataOutputStream(bytes)) {
                text(dao.currency() ?: fallback)
                val categories = dao.categories().first()
                writeInt(categories.size)
                categories.forEach { writeLong(it.id); text(it.name); text(it.iconKey); text(it.colorKey); writeInt(it.sortOrder) }
                val budgets = dao.allBudgets()
                writeInt(budgets.size)
                budgets.forEach { text(it.yearMonth); writeLong(it.limitCents) }
                val caps = dao.allLimits()
                writeInt(caps.size)
                caps.forEach { text(it.month); writeLong(it.categoryId); writeLong(it.cents) }
                val plans = dao.plans().first()
                writeInt(plans.size)
                plans.forEach {
                    writeLong(it.id); writeLong(it.cents); writeLong(it.category); writeLong(it.anchor)
                    writeInt(it.frequency); text(it.note); writeLong(it.untilDay ?: Long.MIN_VALUE)
                    writeInt(it.occurrence); writeBoolean(it.paused)
                }
                val rows = dao.ledger()
                writeInt(rows.size)
                rows.forEach {
                    writeLong(it.id); writeLong(it.amountCents); writeLong(it.categoryId); writeLong(it.dateEpochDay)
                    text(it.note); writeLong(it.createdAt); writeBoolean(it.id in favorites)
                }
            }
            bytes.toByteArray()
        }
    }

    suspend fun restore(app: SobrouApplication, bytes: ByteArray) {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        val favorites = mutableSetOf<String>()
        val db = app.database
        val dao = db.dao()
        with(input) {
            fun count() = readInt().also { require(it in 0..available() / 8) }
            val currency = requireNotNull(text())
            require(currency in UserPreferences.currencies)
            db.withTransaction {
                dao.clearPlans(); dao.clearExpenses(); dao.clearBudgets(); dao.clearLimits(); dao.clearCategories()
                dao.saveCurrency(CurrencyState(currency))
                val ids = mutableSetOf<Long>()
                repeat(count()) {
                    val id = readLong()
                    require(id > 0 && ids.add(id))
                    dao.insertCategory(CategoryEntity(id, requireNotNull(text()), requireNotNull(text()), requireNotNull(text()), readInt()))
                }
                require((1L..8L).all(ids::contains))
                repeat(count()) { dao.saveBudget(MonthlyBudgetEntity(requireNotNull(text()), readLong())) }
                repeat(count()) {
                    val cap = CategoryLimit(requireNotNull(text()), readLong(), readLong())
                    YearMonth.parse(cap.month)
                    require(cap.categoryId in ids)
                    dao.saveLimit(cap)
                }
                repeat(count()) {
                    val id = readLong()
                    val plan = Schedule(readLong(), readLong(), readLong(), readInt(), text(),
                        readLong().takeUnless { it == Long.MIN_VALUE }, readInt(), readBoolean(), id)
                    require(id > 0 && plan.category in ids && plan.date().year in 1..9999)
                    dao.schedule(plan)
                }
                val totals = mutableMapOf<YearMonth, Long>()
                repeat(count()) {
                    val id = readLong()
                    val row = ExpenseEntity(readLong(), readLong(), readLong(), text(), readLong(), id)
                    require(id > 0 && row.categoryId in ids)
                    val month = YearMonth.from(LocalDate.ofEpochDay(row.dateEpochDay))
                    totals[month] = Math.addExact(totals[month] ?: 0, row.amountCents)
                    dao.insert(row)
                    if (readBoolean()) favorites.add(id.toString())
                }
                check(available() == 0)
            }
        }
        app.settings.edit {
            it[stringSetPreferencesKey("favorites")] = favorites
            it[stringPreferencesKey("currency")] = db.dao().currency()!!
            it[booleanPreferencesKey("setup_complete")] = true
        }
    }

    fun read(app: SobrouApplication, uri: Uri): ByteArray {
        require(uri.scheme == "content")
        val data = ByteArrayOutputStream()
        requireNotNull(app.contentResolver.openInputStream(uri)).use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                require(n > 0 && data.size() + n <= LIMIT)
                data.write(buf, 0, n)
            }
        }
        return data.toByteArray()
    }

    suspend fun write(app: SobrouApplication, uri: Uri, material: ByteArray) {
        require(uri.scheme == "content")
        val bytes = seal(snapshot(app), material)
        requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
        check(read(app, uri).contentEquals(bytes))
        app.settings.edit { it[last] = System.currentTimeMillis(); it[failed] = false }
    }

    private fun wrappingKey(app: SobrouApplication) =
        Base64.decode(DatabaseKey.readOrCreate(app, "backup-weekly"), Base64.NO_WRAP)

    suspend fun configure(app: SobrouApplication, tree: Uri, material: ByteArray) {
        val key = wrappingKey(app)
        val encrypted = try { encrypt(material, key, byteArrayOf()) } finally { key.fill(0) }
        app.settings.edit {
            it[directory] = tree.toString()
            it[wrapped] = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        }
    }

    suspend fun disable(app: SobrouApplication) {
        val tree = app.settings.data.first()[directory]
        app.settings.edit { it.remove(directory); it.remove(wrapped); it.remove(failed) }
        if (tree != null) {
            try { app.contentResolver.releasePersistableUriPermission(tree.toUri(), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            catch (_: SecurityException) { /* A pasta já foi revogada. */ }
        }
    }

    suspend fun weekly(app: SobrouApplication) = weekly(app) { tree ->
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        requireNotNull(DocumentsContract.createDocument(app.contentResolver, parent,
            "application/octet-stream", "Sobrou-${LocalDate.now()}-${System.currentTimeMillis()}.sobrou"))
    }

    internal suspend fun weekly(app: SobrouApplication, destination: (Uri) -> Uri) {
        val prefs = app.settings.data.first()
        val tree = (prefs[directory] ?: return).toUri()
        val key = wrappingKey(app)
        val material = try { decrypt(Base64.decode(requireNotNull(prefs[wrapped]), Base64.NO_WRAP), key, 0) }
            finally { key.fill(0) }
        try {
            write(app, destination(tree), material)
        } finally { material.fill(0) }
    }
}
