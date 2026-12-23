# Sobrou 0.0.4-beta

## Como testar a aparência

Use uma instalação de testes com dados fictícios. Se você já usa o APK de distribuição, não o desinstale para instalar uma versão Debug. A desinstalação apaga os dados.

1. Abra Ajustes → Aparência. Confira a barra como visualização inicial e alterne entre verde, azul, violeta e terracota. Em Tema, experimente claro, escuro e seguir o sistema.
2. Defina um limite de R$ 1.000,00 e registre R$ 150,00 e R$ 100,00 na mesma categoria e R$ 50,00 em outra.
3. Em Limite no Início, selecione Círculo por categoria. Espere 30% de uso, R$ 700,00 disponíveis e duas entradas de R$ 250,00 e R$ 50,00 na legenda. Toque na primeira para abrir o histórico daquela categoria no mês atual.
4. Escolha Círculo por gasto. As três entradas devem aparecer separadas. Toque em uma para editar exatamente aquele gasto. Cancele para preservar os dados de exemplo.
5. Acrescente R$ 800,00. O total será de R$ 1.100,00. Confira 110% de uso e R$ 100,00 acima do limite. Todas as fatias continuam representadas em proporção ao total gasto.
6. Toque em Ocultar valores no Início. O círculo, a legenda, os percentuais e os valores devem desaparecer. Feche e abra o app para verificar a persistência.
7. Com mais de cinco gastos, use as setas da legenda. Confira se as cores continuam associadas aos lançamentos após uma edição.

## Como funciona

O DataStore guarda as opções de aparência, sem copiar as notas financeiras. O Room continua guardando os lançamentos em centavos. O gráfico agrupa os dados do mês inteiro e arredonda apenas as coordenadas do desenho. Valores muito pequenos podem ser imperceptíveis no círculo, mas continuam na legenda. Os oito tons se repetem conforme o identificador. A data, o número e o valor ajudam a distinguir gastos.

O botão de ocultar tem o mesmo alcance da versão anterior, apenas no Início. Ative o bloqueio em Ajustes para proteger a abertura e o retorno ao app.

## Testes

- Os testes locais cobrem cálculos, arredondamento, limites, restauração das preferências, contraste, legenda, visibilidade e regressões do app.
- Os testes no aparelho usam um pacote separado, com o sufixo .isolatedtests. Eles verificam a proteção de dados, a tela bloqueada, a restauração dos gráficos ao abrir o app e os destinos da legenda.
- Para repetir no PowerShell, execute `./gradlew.bat :app:androidApp:testDebugUnitTest :app:androidApp:lintDebug :app:androidApp:lintRelease`. Com o dispositivo de testes conectado, execute `./gradlew.bat :app:androidApp:connectedDebugAndroidTest -PsobrouIsolatedTests`.

## Arquivos desta etapa

- [app/androidApp/build.gradle.kts](app/androidApp/build.gradle.kts)
- [app/androidApp/src/androidTest/kotlin/com/sobrou/app/EncryptedStorageTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/EncryptedStorageTest.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/MainActivity.kt](app/androidApp/src/main/kotlin/com/sobrou/app/MainActivity.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/data/preferences/UserPreferences.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/preferences/UserPreferences.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/navigation/SobrouNavigation.kt](app/androidApp/src/main/kotlin/com/sobrou/app/navigation/SobrouNavigation.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomePreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomePreview.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomeScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomeScreen.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomeViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomeViewModel.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsScreen.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsViewModel.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/theme/Theme.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/theme/Theme.kt)
- [app/androidApp/src/main/res/values-de/strings.xml](app/androidApp/src/main/res/values-de/strings.xml)
- [app/androidApp/src/main/res/values-en/strings.xml](app/androidApp/src/main/res/values-en/strings.xml)
- [app/androidApp/src/main/res/values-es/strings.xml](app/androidApp/src/main/res/values-es/strings.xml)
- [app/androidApp/src/main/res/values-fr/strings.xml](app/androidApp/src/main/res/values-fr/strings.xml)
- [app/androidApp/src/main/res/values-it/strings.xml](app/androidApp/src/main/res/values-it/strings.xml)
- [app/androidApp/src/main/res/values-pt/strings.xml](app/androidApp/src/main/res/values-pt/strings.xml)
- [app/androidApp/src/main/res/values/strings.xml](app/androidApp/src/main/res/values/strings.xml)
- [app/androidApp/src/test/kotlin/com/sobrou/app/PrivacyUiTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/PrivacyUiTest.kt)
- [app/androidApp/src/test/kotlin/com/sobrou/app/StorageTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/StorageTest.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/ChartData.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/ChartData.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/LimitRing.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/LimitRing.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/AppearanceDialog.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/AppearanceDialog.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/theme/AppearanceLabels.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/theme/AppearanceLabels.kt)
- [app/androidApp/src/test/kotlin/com/sobrou/app/ChartTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/ChartTest.kt)
