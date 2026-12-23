# Sobrou 0.0.3-beta

## Como testar o histórico

Use dados de exemplo em uma instalação de testes.

1. Cadastre um gasto de R$ 12,34 com a nota “Café da manhã” hoje. Cadastre outro de R$ 5,00 em outra categoria, com a nota “Café da tarde” ontem.
2. Abra Gastos, selecione Últimos 7 dias e digite CAFE. Confira dois resultados e R$ 17,34.
3. Escolha a categoria do primeiro gasto. Confira um resultado e R$ 12,34.
4. Remova a categoria e selecione Hoje. Apenas o primeiro gasto deve aparecer.
5. Selecione Período personalizado. Marque ontem e hoje e aplique. As duas datas devem entrar no total.
6. Edite a nota de um dos gastos para “Chá”. Ele deve sair dos resultados da busca por CAFE.
7. Toque em Limpar filtros. Confira o mês atual sem busca nem categoria. Se ontem foi no mês passado, use as setas para localizar o outro gasto.
8. Exclua um lançamento de teste e toque em Desfazer. Confira a volta do lançamento e do valor no total.

## Regras

A busca compara trechos de notas sem distinguir maiúsculas ou acentos. Os caracteres % e _ são literais. Os períodos de 7 e 30 dias incluem hoje. Os valores persistidos continuam em centavos Long. O total de vários meses usa soma inteira de precisão ampliada. Nenhuma migração de banco é necessária.

## Arquivos desta etapa

- [app/androidApp/build.gradle.kts](app/androidApp/build.gradle.kts)
- [app/androidApp/src/androidTest/kotlin/com/sobrou/app/LocaleTest.kt](app/androidApp/src/androidTest/kotlin/com/sobrou/app/LocaleTest.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/data/local/SobrouDao.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/local/SobrouDao.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/data/repository/ExpenseRepository.kt](app/androidApp/src/main/kotlin/com/sobrou/app/data/repository/ExpenseRepository.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/navigation/SobrouNavigation.kt](app/androidApp/src/main/kotlin/com/sobrou/app/navigation/SobrouNavigation.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesScreen.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesScreen.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesViewModel.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpensesViewModel.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/util/DisplayFormats.kt](app/androidApp/src/main/kotlin/com/sobrou/app/util/DisplayFormats.kt)
- [app/androidApp/src/main/res/values-de/strings.xml](app/androidApp/src/main/res/values-de/strings.xml)
- [app/androidApp/src/main/res/values-en/strings.xml](app/androidApp/src/main/res/values-en/strings.xml)
- [app/androidApp/src/main/res/values-es/strings.xml](app/androidApp/src/main/res/values-es/strings.xml)
- [app/androidApp/src/main/res/values-fr/strings.xml](app/androidApp/src/main/res/values-fr/strings.xml)
- [app/androidApp/src/main/res/values-it/strings.xml](app/androidApp/src/main/res/values-it/strings.xml)
- [app/androidApp/src/main/res/values-pt/strings.xml](app/androidApp/src/main/res/values-pt/strings.xml)
- [app/androidApp/src/main/res/values/strings.xml](app/androidApp/src/main/res/values/strings.xml)
- [app/androidApp/src/test/kotlin/com/sobrou/app/PrivacyUiTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/PrivacyUiTest.kt)
- [app/androidApp/src/test/kotlin/com/sobrou/app/StorageTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/StorageTest.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpenseFilters.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/ExpenseFilters.kt)
- [app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/PeriodSelector.kt](app/androidApp/src/main/kotlin/com/sobrou/app/ui/expenses/PeriodSelector.kt)
- [app/androidApp/src/test/kotlin/com/sobrou/app/ExpenseFiltersTest.kt](app/androidApp/src/test/kotlin/com/sobrou/app/ExpenseFiltersTest.kt)
