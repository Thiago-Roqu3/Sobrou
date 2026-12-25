package com.sobrou.app.data.repository

import androidx.room.withTransaction
import com.sobrou.app.data.local.*
import com.sobrou.app.data.preferences.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.net.URL
import java.time.*
import javax.net.ssl.HttpsURLConnection

internal data class Quote(
    val from: String,
    val to: String,
    val rate: BigDecimal,
    val timestamp: Instant,
    val requested: Instant = Instant.now(),
) {
    fun valid(now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): Boolean =
        rate.signum() > 0 && from != to && from in UserPreferences.currencies && to in UserPreferences.currencies &&
            timestamp.atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate() &&
            !timestamp.isAfter(now.plusSeconds(60)) && !now.isBefore(requested) && now < requested.plusSeconds(120)

    fun convert(cents: Long): Long =
        cents.toBigDecimal().multiply(rate).setScale(0, RoundingMode.HALF_UP).longValueExact()
            .also { require(it > 0 || cents == 0L) }
}

internal object Exchange {
    private val precision = MathContext.DECIMAL128

    suspend fun fetch(from: String, to: String): Quote = withContext(Dispatchers.IO) {
        val url = URL("https://economia.awesomeapi.com.br/json/last/USD-BRL,EUR-USD,USD-JPY,USD-KRW,USD-CNY")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            check(connection.responseCode == 200)
            val json = connection.inputStream.bufferedReader().use { it.readText() }
            parse(JSONObject(json), from, to)
        } finally {
            connection.disconnect()
        }
    }

    fun parse(json: JSONObject, from: String, to: String): Quote {
        val dates = mutableListOf<Instant>()
        fun unitsPerDollar(code: String): BigDecimal {
            if (code == "USD") return BigDecimal.ONE
            val key = if (code == "EUR") "EURUSD" else "USD$code"
            val row = json.getJSONObject(key)
            check(row.getString("code") + row.getString("codein") == key)
            dates.add(Instant.ofEpochSecond(row.getLong("timestamp")))
            val bid = row.getString("bid").toBigDecimal()
            val ask = row.getString("ask").toBigDecimal()
            require(bid.signum() > 0 && ask >= bid && bid.scale() in 0..16 && ask.scale() in 0..16)
            val mid = (bid + ask).divide(BigDecimal.valueOf(2))
            return if (code == "EUR") BigDecimal.ONE.divide(mid, precision) else mid
        }
        val rate = unitsPerDollar(to).divide(unitsPerDollar(from), precision)
        return Quote(from, to, rate, dates.min()).also { quote ->
            check(dates.all { quote.copy(timestamp = it).valid() })
        }
    }

    suspend fun apply(db: SobrouDatabase, quote: Quote, previous: String) {
        db.withTransaction {
            val dao = db.dao()
            check(quote.valid() && (dao.currency() ?: previous) == quote.from)
            val totals = mutableMapOf<YearMonth, Long>()
            var after = 0L
            while (true) {
                val rows = dao.batch(after)
                if (rows.isEmpty()) break
                for (row in rows) {
                    val amount = quote.convert(row.amountCents)
                    val month = YearMonth.from(LocalDate.ofEpochDay(row.dateEpochDay))
                    totals[month] = Math.addExact(totals[month] ?: 0L, amount)
                    check(dao.update(row.copy(amountCents = amount)) == 1)
                }
                after = rows.last().id
            }
            dao.plans().first().forEach { check(dao.updatePlan(it.copy(cents = quote.convert(it.cents))) == 1) }
            dao.allLimits().forEach { dao.saveLimit(it.copy(cents = quote.convert(it.cents))) }
            dao.allBudgets().forEach { dao.saveBudget(it.copy(limitCents = quote.convert(it.limitCents))) }
            dao.accounts().first().forEach {
                val balance = if (it.initialCents < 0) -quote.convert(Math.negateExact(it.initialCents)) else quote.convert(it.initialCents)
                check(dao.updateAccount(it.copy(initialCents = balance)) == 1)
            }
            dao.rules().forEach { check(dao.updateRule(it.copy(amountCents = quote.convert(it.amountCents))) == 1) }
            dao.incomes().forEach { check(dao.updateIncome(it.copy(amountCents = quote.convert(it.amountCents))) == 1) }
            dao.transfers().forEach { check(dao.updateTransfer(it.copy(amountCents = quote.convert(it.amountCents))) == 1) }
            dao.saveCurrency(CurrencyState(quote.to))
        }
    }
}
