# Sobrou

**Pré-lançamento 0.0.6-beta** · [Baixar APK](https://github.com/Thiago-Roqu3/Sobrou/releases/download/v0.0.6-beta/Sobrou-0.0.6-beta.apk) · [SHA-512](https://github.com/Thiago-Roqu3/Sobrou/releases/download/v0.0.6-beta/Sobrou-0.0.6-beta.apk.sha512) · [Notas da versão](CHANGELOG.md)

Aplicativo Android para acompanhar quanto ainda dá para gastar no mês. O controle financeiro funciona offline, sem cadastro.

## Funcionalidades

- Limite mensal, saldo disponível e estimativa diária incluindo o dia atual.
- Registro em centavos, categorias, notas e datas no formato do idioma escolhido.
- Histórico por dia com busca por nota, filtros por período e categoria, edição, exclusão e opção de desfazer.
- Resumo por categoria e comparação com o mês anterior.
- Temas claro e escuro, quatro paletas, barra ou círculo de gastos e opção de ocultar valores no Início.
- Bloqueio opcional por biometria ou credencial do aparelho.
- Duplicação para hoje com opção de desfazer e comparação mensal por categoria.

## Atualizações

A partir da primeira abertura, o Android agenda a consulta ao GitHub com intervalo de 12 horas. A conexão e o modo de economia de bateria podem atrasá-la. Inclui betas públicas com APK disponível.

Ao encontrar uma versão mais recente, o Sobrou mostra um aviso dentro do app. Você pode abrir a página oficial no GitHub ou ignorar aquela versão. A instalação é manual.

## Privacidade

A consulta é ativada por padrão. Para desativá-la, acesse **Ajustes → Sobre → Buscar atualizações**. O app usa a internet para consultar as versões públicas. O GitHub recebe o endereço IP e dados técnicos da conexão. Nenhum gasto, nota ou saldo é enviado. O controle financeiro continua funcionando offline e sem cadastro.## Idiomas e moeda

Em **Ajustes → Aparência → Idioma**, escolha português do Brasil, português de Portugal, inglês, espanhol, francês, italiano, alemão, japonês, coreano ou chinês simplificado. Também é possível acompanhar o idioma do aparelho. A partir do Android 13, a escolha fica disponível nas configurações do sistema.

A moeda continua sendo o real brasileiro (BRL). O idioma altera a apresentação de datas, valores e percentuais, sem converter dinheiro nem modificar as notas.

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

## Cuidados com os dados

O Sobrou protege a senha do banco com o Android Keystore. O bloqueio opcional controla a interface. A opção de ocultar valores aplica-se à tela Início.

Ainda não há backup ou sincronização. Desinstalar o aplicativo, limpar os dados ou perder a chave local pode tornar os registros irrecuperáveis. Para instalar uma atualização sobre uma versão existente, mantenha a mesma assinatura.

Este repositório contém o código-fonte. As chaves de assinatura e os APKs ficam fora do controle de versão.
