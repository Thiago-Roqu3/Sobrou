# Sobrou 0.0.5-beta

## Idiomas e comparação mensal

1. Abra Ajustes → Idioma. Selecione Português (Portugal) e confirme que Ajustes passa a Definições e Gastos passa a Despesas.
2. Escolha 日本語, 한국어 ou 简体中文 e confira a data e os valores no histórico. A moeda permanece o real brasileiro. As notas mantêm o texto original.
3. Volte à primeira opção para acompanhar o sistema. No Android 13 ou posterior a escolha também aparece nas definições de idioma do Android. Nas versões anteriores fica guardada localmente.
4. Para testar a comparação numa instalação de testes, registe R$ 100,00 em dezembro e R$ 45,00 no janeiro seguinte. Em Resumo, janeiro deve indicar R$ 55,00 a menos.
5. Edite a despesa de dezembro para R$ 45,00 e confira o empate. Sem despesas registadas no mês anterior, o resumo indica a ausência de dados. O mês em andamento é comparado com o mês anterior completo.

## Revisão antes da publicação

Use uma instalação de testes para não alterar seu orçamento pessoal.

1. Em Ajustes, tente salvar um limite de R$ 0,00. O botão deve ficar desativado. Defina R$ 100,00 e confirme o valor no Início.
2. Toque em + e registre R$ 12,34 em Alimentação com a nota “Café teste”. Com o mês vazio antes desse lançamento, devem sobrar R$ 87,66.
3. Em Gastos, escolha os últimos sete dias e procure “cafe teste”. Gire o aparelho. O período e a pesquisa devem continuar aplicados. Edite para R$ 54,32 e confira se sobraram R$ 45,68.
4. Exclua o gasto e toque em Desfazer. Confira se o valor reaparece uma única vez no histórico e no Resumo.
5. Em Ajustes, alterne os temas e as formas de visualizar o limite. Confira se tocar na legenda abre a categoria ou o lançamento correto. Oculte o saldo e verifique o Início.
6. Aumente a fonte nas configurações do Android e teste em retrato e paisagem. Confira os títulos, a troca de mês, o botão + e o botão de salvar com o teclado aberto. Em espaços estreitos, a barra pode mostrar apenas os ícones. Com TalkBack, verifique os nomes das quatro abas.
7. Ative o bloqueio em Ajustes em um aparelho com credencial configurada. Saia do app, volte, cancele a autenticação e depois desbloqueie. Confira se o conteúdo fica oculto até a autenticação.

## Como repetir os testes automáticos

Na raiz do projeto, use o terminal do Android Studio no Windows. Para os testes no aparelho, conecte um dispositivo de testes com depuração USB habilitada. A opção de isolamento usa outro identificador de aplicativo.

```powershell
.\gradlew.bat :app:androidApp:connectedDebugAndroidTest -PsobrouIsolatedTests
.\gradlew.bat :app:androidApp:testDebugUnitTest :app:androidApp:lintDebug :app:androidApp:lintRelease :app:androidApp:assembleDebug :app:androidApp:assembleRelease
```

## Arquivos da etapa

- [app/androidApp/build.gradle.kts](app/androidApp/build.gradle.kts)
- [app/androidApp/src/androidTest/kotlin/com/sobrou/app/EncryptedStorageTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/EncryptedStorageTest.kt)
- [app/androidApp/src/androidTest/kotlin/com/sobrou/app/HistoryJourneyTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/HistoryJourneyTest.kt)
- [app/androidApp/src/androidTest/kotlin/com/sobrou/app/LocaleTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/LocaleTest.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/Language.kt](app/androidApp/src/main/kotlin/com/sobrou/app/Language.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/MainActivity.kt](app/androidApp/src/main/kotlin/com/sobrou/app/MainActivity.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/data/local/SobrouDao.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/local/SobrouDao.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/navigation/SobrouNavigation.kt](app/androidApp/src/main/kotlin/com/sobrou/app/navigation/SobrouNavigation.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/BankInput.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/BankInput.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/CategoryIcon.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/CategoryIcon.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/MonthSelector.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/MonthSelector.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/SobrouBottomBar.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/SobrouBottomBar.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/SobrouCard.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/components/SobrouCard.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/editor/ExpenseEditorSheet.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/editor/ExpenseEditorSheet.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/editor/ExpensePreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/editor/ExpensePreview.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesScreen.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesViewModel.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/HistoryPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/HistoryPreview.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/PeriodSelector.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/PeriodSelector.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomePreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomePreview.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomeScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/HomeScreen.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/LimitRing.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/home/LimitRing.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/onboarding/OnboardingPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/onboarding/OnboardingPreview.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/LanguageSetting.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/LanguageSetting.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsPreview.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/settings/SettingsScreen.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryPreview.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryPreview.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryScreen.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/summary/SummaryViewModel.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/util/DisplayFormats.kt](app/androidApp/src/main/kotlin/com/sobrou/app/util/DisplayFormats.kt)
- [app/androidApp/src/main/res/values-de/strings.xml](app/androidApp/src/main/res/values-de/strings.xml)
- [app/androidApp/src/main/res/values-en/strings.xml](app/androidApp/src/main/res/values-en/strings.xml)
- [app/androidApp/src/main/res/values-es/strings.xml](app/androidApp/src/main/res/values-es/strings.xml)
- [app/androidApp/src/main/res/values-fr/strings.xml](app/androidApp/src/main/res/values-fr/strings.xml)
- [app/androidApp/src/main/res/values-it/strings.xml](app/androidApp/src/main/res/values-it/strings.xml)
- [app/androidApp/src/main/res/values-ja/strings.xml](app/androidApp/src/main/res/values-ja/strings.xml)
- [app/androidApp/src/main/res/values-ko/strings.xml](app/androidApp/src/main/res/values-ko/strings.xml)
- [app/androidApp/src/main/res/values-pt-rPT/strings.xml](app/androidApp/src/main/res/values-pt-rPT/strings.xml)
- [app/androidApp/src/main/res/values-pt/strings.xml](app/androidApp/src/main/res/values-pt/strings.xml)
- [app/androidApp/src/main/res/values-zh/strings.xml](app/androidApp/src/main/res/values-zh/strings.xml)
- [app/androidApp/src/main/res/values/strings.xml](app/androidApp/src/main/res/values/strings.xml)
- [app/androidApp/src/main/res/xml/locales_config.xml](app/androidApp/src/main/res/xml/locales_config.xml)
- [app/androidApp/src/test/kotlin/com/sobrou/app/LayoutReviewTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/LayoutReviewTest.kt)
- [app/androidApp/src/test/kotlin/com/sobrou/app/LegacyLanguageTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/LegacyLanguageTest.kt)
- [app/androidApp/src/test/kotlin/com/sobrou/app/PrivacyUiTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/PrivacyUiTest.kt)
- [app/androidApp/src/test/kotlin/com/sobrou/app/StorageTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/StorageTest.kt)
