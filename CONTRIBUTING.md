# Desenvolvimento do Sobrou

## Como executar

Abra a raiz do repositório no Android Studio e aguarde a sincronização do Gradle. Use JDK 21 e o SDK Android 37.1 para compilar. Execute o módulo `:app:androidApp` em um dispositivo ou emulador com Android 7.0 (API 24) ou posterior. A primeira compilação precisa de conexão para baixar dependências.

No Windows, execute na raiz do projeto com PowerShell:

```powershell
.\gradlew.bat :app:androidApp:assembleDebug
.\gradlew.bat :app:androidApp:testDebugUnitTest
```

No macOS ou Linux, use `./gradlew` no lugar de `.\gradlew.bat`. Para os testes instrumentados, conecte um aparelho de teste e rode:

```sh
./gradlew :app:androidApp:connectedDebugAndroidTest -PsobrouIsolatedTests
```

A opção de isolamento usa outro identificador de aplicativo para separar os dados de teste.

## Organização

O [módulo Android](app/androidApp/) usa Kotlin, Jetpack Compose, Material 3, ViewModels, corrotinas e Flow. Os dados financeiros ficam no Room com SQLCipher e as preferências no DataStore.

- [Código do aplicativo](app/androidApp/src/main/kotlin/com/sobrou/app/)
- [Testes locais](app/androidApp/src/test/)
- [Testes no dispositivo](app/androidApp/src/androidTest/)

## Como apresentar uma atualização

- Comece pelo benefício para quem usa o app e indique onde encontrar cada novidade.
- Inclua o link do APK oficial, a versão e o arquivo de verificação.
- Explique mudanças de privacidade em linguagem simples, com o caminho das opções relevantes.
- Mantenha detalhes de implementação, diagnósticos e relatórios de teste na documentação de desenvolvimento. Evite promessas absolutas de segurança.
- Para atualizar, oriente a instalação sobre a versão oficial anterior. Preserve o certificado de distribuição e mantenha os arquivos de assinatura fora do repositório.
