# Sobrou 0.0.6-beta • versão interna 9

## Como testar no A36

1. Se a 0.0.5 oficial estiver instalada, instale o APK por cima dela. Não desinstale nem limpe os dados. Se o sistema recusar a atualização, pare e confira a assinatura.
2. Confira o limite, o histórico, o tema e o idioma. Em Gastos, selecione um mês anterior e toque em **Duplicar para hoje**. A cópia recebe a data atual. Os filtros continuam ativos, então ela pode aparecer apenas ao voltar ao mês atual.
3. Toque em **Desfazer**. Confira se o original continua intacto e se o total voltou ao valor inicial. Teste também uma nota vazia. A proteção contra toque duplo impede uma segunda duplicação em menos de 700 ms ou com gravação em curso.
4. Em Resumo, abaixo do gráfico, confira os dois valores por categoria. De R$ 500,00 para R$ 420,00, espere R$ 80,00 a menos e 16%. De R$ 200,00 para R$ 250,00, espere R$ 50,00 a mais e 25%. O mês atual é parcial. Uma categoria sem base anterior não recebe percentual. Sem gastos no mês selecionado, a redução é de 100%.
5. Confira as duas telas com fonte ampliada, giro da tela, modo escuro e um segundo idioma. Verifique os gráficos, as paletas, a busca, a edição, a exclusão, o saldo oculto e o desbloqueio com sua credencial.

6. Em Ajustes → Sobre, desative e reative Buscar atualizações. Confira a persistência ao reabrir o app. Sem conexão, verifique o histórico e a edição. Só versões posteriores com APK devem gerar o aviso.
7. O agendamento é único e depende de conexão. O teste automatizado confere o intervalo de 43.200.000 ms, a comparação numérica das versões, a filtragem de releases e a opção de ignorar. A execução real em segundo plano está sujeita ao Android.

## Verificações

Passaram 61 testes locais e 16 no Galaxy A36, incluindo uma consulta real ao GitHub feita em uma cópia de testes separada. O código no repositório inclui 15 testes de aparelho que podem ser executados sem essa consulta externa. As variantes debug e release passaram no Lint.

A atualização anterior foi ensaiada em uma instalação de teste isolada da 0.0.5 para a candidata local da 0.0.6, código 8. O código 9 mantém o esquema de dados. Para executar os testes no aparelho, use o pacote isolado conforme o README.

SHA-512 do código 9

`7fbcddae2110f3514664a5f0b0b6c748d7a30938e8dd7fade78f72ba22efb6ea2efe9e37c36823e94e41c9a2a32b0882f62456960138fd777aacfc85fbec08f1`

## Inventário da candidata anterior

Comparação automática com a tag v0.0.5-beta antes de adicionar este relatório. Os arquivos têm verificações por tipo. A revisão manual foi concentrada nos fluxos alterados e suas dependências. O guia de execução do Gradle está no README. Os links abaixo são relativos à raiz do repositório.

| Arquivo | Estado | Verificação |
|---|---|---|
| [.gitattributes](.gitattributes) | Igual | Leitura UTF-8 |
| [.gitignore](.gitignore) | Igual | Leitura UTF-8 |
| [build.gradle.kts](app/androidApp/build.gradle.kts) | Alterado | Configuração Gradle |
| [proguard-rules.pro](app/androidApp/proguard-rules.pro) | Igual | Leitura UTF-8 |
| [1.json](app/androidApp/schemas/com.sobrou.app.data.local.SobrouDatabase/1.json) | Igual | Estrutura JSON |
| [EncryptedStorageTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/EncryptedStorageTest.kt) | Alterado | Pacote Kotlin e compilação |
| [HistoryJourneyTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/HistoryJourneyTest.kt) | Alterado | Pacote Kotlin e compilação |
| [LocaleTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/LocaleTest.kt) | Igual | Pacote Kotlin e compilação |
| [RoomDeviceTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/RoomDeviceTest.kt) | Igual | Pacote Kotlin e compilação |
| [AndroidManifest.xml](app/androidApp/src/main/AndroidManifest.xml) | Igual | Estrutura XML |
| [DatabaseKey.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/local/DatabaseKey.kt) | Igual | Pacote Kotlin e compilação |
| [Entities.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/local/Entities.kt) | Igual | Pacote Kotlin e compilação |
| [LegacyImport.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/local/LegacyImport.kt) | Igual | Pacote Kotlin e compilação |
| [SobrouDao.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/local/SobrouDao.kt) | Igual | Pacote Kotlin e compilação |
| [SobrouDatabase.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/local/SobrouDatabase.kt) | Igual | Pacote Kotlin e compilação |
| [UserPreferences.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/preferences/UserPreferences.kt) | Igual | Pacote Kotlin e compilação |
| [BudgetRepository.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/repository/BudgetRepository.kt) | Igual | Pacote Kotlin e compilação |
| [ExpenseRepository.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/repository/ExpenseRepository.kt) | Alterado | Pacote Kotlin e compilação |
| [BudgetCalculator.kt](app/androidApp/src/main/kotlin/com/sobrou/app/domain/BudgetCalculator.kt) | Igual | Pacote Kotlin e compilação |
| [Language.kt](app/androidApp/src/main/kotlin/com/sobrou/app/Language.kt) | Igual | Pacote Kotlin e compilação |
| [MainActivity.kt](app/androidApp/src/main/kotlin/com/sobrou/app/MainActivity.kt) | Igual | Pacote Kotlin e compilação |
| [SobrouNavigation.kt](app/androidApp/src/main/kotlin/com/sobrou/app/navigation/SobrouNavigation.kt) | Alterado | Pacote Kotlin e compilação |
| [SobrouApplication.kt](app/androidApp/src/main/kotlin/com/sobrou/app/SobrouApplication.kt) | Igual | Pacote Kotlin e compilação |
| [ThemeDemo.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ThemeDemo.kt) | Igual | Pacote Kotlin e compilação |
| [AccessibilityPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/AccessibilityPreview.kt) | Igual | Pacote Kotlin e compilação |
| [BankInput.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/BankInput.kt) | Igual | Pacote Kotlin e compilação |
| [CategoryIcon.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/CategoryIcon.kt) | Igual | Pacote Kotlin e compilação |
| [MonthSelector.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/MonthSelector.kt) | Igual | Pacote Kotlin e compilação |
| [SobrouBottomBar.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/SobrouBottomBar.kt) | Igual | Pacote Kotlin e compilação |
| [SobrouCard.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/SobrouCard.kt) | Igual | Pacote Kotlin e compilação |
| [ExpenseEditorSheet.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/editor/ExpenseEditorSheet.kt) | Igual | Pacote Kotlin e compilação |
| [ExpenseEditorViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/editor/ExpenseEditorViewModel.kt) | Alterado | Pacote Kotlin e compilação |
| [ExpensePreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/editor/ExpensePreview.kt) | Igual | Pacote Kotlin e compilação |
| [ExpenseFilters.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpenseFilters.kt) | Igual | Pacote Kotlin e compilação |
| [ExpensesScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesScreen.kt) | Alterado | Pacote Kotlin e compilação |
| [ExpensesViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesViewModel.kt) | Igual | Pacote Kotlin e compilação |
| [HistoryPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/HistoryPreview.kt) | Igual | Pacote Kotlin e compilação |
| [PeriodSelector.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/PeriodSelector.kt) | Igual | Pacote Kotlin e compilação |
| [ChartData.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/ChartData.kt) | Igual | Pacote Kotlin e compilação |
| [HomePreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomePreview.kt) | Igual | Pacote Kotlin e compilação |
| [HomeScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomeScreen.kt) | Igual | Pacote Kotlin e compilação |
| [HomeViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomeViewModel.kt) | Igual | Pacote Kotlin e compilação |
| [LimitRing.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/LimitRing.kt) | Igual | Pacote Kotlin e compilação |
| [OnboardingPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/onboarding/OnboardingPreview.kt) | Igual | Pacote Kotlin e compilação |
| [OnboardingScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/onboarding/OnboardingScreen.kt) | Igual | Pacote Kotlin e compilação |
| [OnboardingViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/onboarding/OnboardingViewModel.kt) | Igual | Pacote Kotlin e compilação |
| [Privacy.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/Privacy.kt) | Igual | Pacote Kotlin e compilação |
| [AppearanceDialog.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/AppearanceDialog.kt) | Igual | Pacote Kotlin e compilação |
| [LanguageSetting.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/LanguageSetting.kt) | Igual | Pacote Kotlin e compilação |
| [SettingsPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsPreview.kt) | Igual | Pacote Kotlin e compilação |
| [SettingsScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsScreen.kt) | Igual | Pacote Kotlin e compilação |
| [SettingsViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsViewModel.kt) | Igual | Pacote Kotlin e compilação |
| [SummaryPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryPreview.kt) | Alterado | Pacote Kotlin e compilação |
| [SummaryScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryScreen.kt) | Alterado | Pacote Kotlin e compilação |
| [SummaryViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryViewModel.kt) | Alterado | Pacote Kotlin e compilação |
| [AppearanceLabels.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/theme/AppearanceLabels.kt) | Igual | Pacote Kotlin e compilação |
| [Theme.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/theme/Theme.kt) | Igual | Pacote Kotlin e compilação |
| [DateFormatter.kt](app/androidApp/src/main/kotlin/com/sobrou/app/util/DateFormatter.kt) | Igual | Pacote Kotlin e compilação |
| [DisplayFormats.kt](app/androidApp/src/main/kotlin/com/sobrou/app/util/DisplayFormats.kt) | Igual | Pacote Kotlin e compilação |
| [MoneyFormatter.kt](app/androidApp/src/main/kotlin/com/sobrou/app/util/MoneyFormatter.kt) | Igual | Pacote Kotlin e compilação |
| [ic_launcher_background.xml](app/androidApp/src/main/res/drawable/ic_launcher_background.xml) | Igual | Estrutura XML |
| [ic_launcher_foreground.xml](app/androidApp/src/main/res/drawable/ic_launcher_foreground.xml) | Igual | Estrutura XML |
| [ic_launcher.xml](app/androidApp/src/main/res/mipmap-anydpi-v26/ic_launcher.xml) | Igual | Estrutura XML |
| [ic_launcher_round.xml](app/androidApp/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml) | Igual | Estrutura XML |
| [ic_launcher.png](app/androidApp/src/main/res/mipmap-hdpi/ic_launcher.png) | Igual | Assinatura e final PNG |
| [ic_launcher_round.png](app/androidApp/src/main/res/mipmap-hdpi/ic_launcher_round.png) | Igual | Assinatura e final PNG |
| [ic_launcher.png](app/androidApp/src/main/res/mipmap-mdpi/ic_launcher.png) | Igual | Assinatura e final PNG |
| [ic_launcher_round.png](app/androidApp/src/main/res/mipmap-mdpi/ic_launcher_round.png) | Igual | Assinatura e final PNG |
| [ic_launcher.png](app/androidApp/src/main/res/mipmap-xhdpi/ic_launcher.png) | Igual | Assinatura e final PNG |
| [ic_launcher_round.png](app/androidApp/src/main/res/mipmap-xhdpi/ic_launcher_round.png) | Igual | Assinatura e final PNG |
| [ic_launcher.png](app/androidApp/src/main/res/mipmap-xxhdpi/ic_launcher.png) | Igual | Assinatura e final PNG |
| [ic_launcher_round.png](app/androidApp/src/main/res/mipmap-xxhdpi/ic_launcher_round.png) | Igual | Assinatura e final PNG |
| [ic_launcher.png](app/androidApp/src/main/res/mipmap-xxxhdpi/ic_launcher.png) | Igual | Assinatura e final PNG |
| [ic_launcher_round.png](app/androidApp/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png) | Igual | Assinatura e final PNG |
| [strings.xml](app/androidApp/src/main/res/values/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-de/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-en/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-es/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-fr/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-it/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-ja/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-ko/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-pt/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-pt-rPT/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [strings.xml](app/androidApp/src/main/res/values-zh/strings.xml) | Alterado | XML, identificadores e parâmetros |
| [data_extraction_rules.xml](app/androidApp/src/main/res/xml/data_extraction_rules.xml) | Igual | Estrutura XML |
| [locales_config.xml](app/androidApp/src/main/res/xml/locales_config.xml) | Igual | Estrutura XML |
| [BudgetCalculatorTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/BudgetCalculatorTest.kt) | Igual | Pacote Kotlin e compilação |
| [CategoryChangeTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/CategoryChangeTest.kt) | Novo | Pacote Kotlin e compilação |
| [ChartTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/ChartTest.kt) | Igual | Pacote Kotlin e compilação |
| [ExpenseFiltersTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/ExpenseFiltersTest.kt) | Igual | Pacote Kotlin e compilação |
| [FinancialIntegrityTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/FinancialIntegrityTest.kt) | Igual | Pacote Kotlin e compilação |
| [FormatterTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/FormatterTest.kt) | Igual | Pacote Kotlin e compilação |
| [LayoutReviewTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/LayoutReviewTest.kt) | Alterado | Pacote Kotlin e compilação |
| [LegacyLanguageTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/LegacyLanguageTest.kt) | Igual | Pacote Kotlin e compilação |
| [PrivacyUiTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/PrivacyUiTest.kt) | Igual | Pacote Kotlin e compilação |
| [SecurityRegressionTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/SecurityRegressionTest.kt) | Igual | Pacote Kotlin e compilação |
| [StartupTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/StartupTest.kt) | Igual | Pacote Kotlin e compilação |
| [StorageTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/StorageTest.kt) | Alterado | Pacote Kotlin e compilação |
| [TestApplication.kt](app/androidApp/src/test/kotlin/com/sobrou/app/TestApplication.kt) | Igual | Pacote Kotlin e compilação |
| [build.gradle.kts](build.gradle.kts) | Igual | Configuração Gradle |
| [CHANGELOG.md](CHANGELOG.md) | Igual | Leitura UTF-8 |
| [libs.versions.toml](gradle/libs.versions.toml) | Igual | Leitura UTF-8 |
| [gradle-wrapper.jar](gradle/wrapper/gradle-wrapper.jar) | Igual | Integridade ZIP |
| [gradle-wrapper.properties](gradle/wrapper/gradle-wrapper.properties) | Igual | Leitura UTF-8 |
| [gradle.properties](gradle.properties) | Igual | Leitura UTF-8 |
| [gradlew](gradlew) | Igual | Leitura UTF-8 |
| [gradlew.bat](gradlew.bat) | Igual | Leitura UTF-8 |
| [README.md](README.md) | Igual | Leitura UTF-8 |
| [settings.gradle.kts](settings.gradle.kts) | Igual | Configuração Gradle |
| [TESTES-0.0.3-beta.md](TESTES-0.0.3-beta.md) | Igual | Leitura UTF-8 |
| [TESTES-0.0.4-beta.md](TESTES-0.0.4-beta.md) | Igual | Leitura UTF-8 |
| [TESTES-0.0.5-beta.md](TESTES-0.0.5-beta.md) | Igual | Leitura UTF-8 |

### Arquivos adicionais da verificação de atualizações

- [UpdateCheck.kt](app/androidApp/src/main/kotlin/com/sobrou/app/UpdateCheck.kt)
- [UpdateUi.kt](app/androidApp/src/main/kotlin/com/sobrou/app/UpdateUi.kt)
- [UpdateCheckTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/UpdateCheckTest.kt)
