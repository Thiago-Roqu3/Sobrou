# Sobrou

**Quanto ainda dá para gastar este mês?** Defina um limite e registre suas despesas. O Sobrou mostra quanto sobrou e quanto você pode gastar por dia até o fim do mês.

[Baixar para Android · 0.1.0-beta](https://github.com/Thiago-Roqu3/Sobrou/releases/download/v0.1.0-beta/Sobrou-0.1.0-beta.apk) · [Novidades](https://github.com/Thiago-Roqu3/Sobrou/releases/tag/v0.1.0-beta) · [SHA-512](https://github.com/Thiago-Roqu3/Sobrou/releases/download/v0.1.0-beta/Sobrou-0.1.0-beta.apk.sha512)

Android 7.0 ou mais recente. O controle de gastos funciona offline e sem cadastro.

## Como começar

1. Defina seu limite mensal. Você pode alterá-lo depois em **Ajustes**.
2. Toque em **+**, digite o valor, escolha a categoria e salve. A data já vem preenchida com o dia de hoje.
3. Confira o saldo no **Início**. Em **Resumo**, veja quanto gastou por categoria e compare com o mês anterior.

Em **Gastos**, pesquise pelas notas ou filtre por período e categoria. Comprou o mesmo item de novo? Toque em **Duplicar para hoje**. Se mudar de ideia, use **Desfazer**.

Marque um gasto com a estrela para adicioná-lo aos favoritos. No **Início**, toque no favorito para registrar uma cópia hoje. Os favoritos ficam ocultos quando o saldo está escondido.

Em **Resumo**, escolha o mês e toque em **Escolher categoria** para definir limites individuais. Toque no limite para editar ou remover. A previsão do mês atual multiplica a média diária até hoje pelo número de dias do mês.

## Calendário e parcelas

No botão **+**, toque em **Uma vez** para escolher uma recorrência ou um parcelamento. A primeira data é a escolhida no formulário. Uma recorrência diária, semanal, mensal ou anual só vira gasto quando você confirma cada pagamento em **Gastos → Calendário**. Ali você também pode pausar, editar ou cancelar a série. Ao retomar, confira os vencimentos em aberto.

Nas compras parceladas, informe o valor total. As parcelas já ficam registradas nos respectivos meses, inclusive as futuras. Os centavos restantes vão para as primeiras parcelas. Por exemplo, R$ 100 em três vezes gera R$ 33,34, R$ 33,33 e R$ 33,33.

## Dados e backup

Em **Ajustes → Dados e backup**, escolha um arquivo ou uma pasta para cópias semanais. Crie uma senha de pelo menos 12 caracteres e guarde-a em separado. A primeira cópia semanal é criada na configuração. As seguintes dependem do agendamento do Android e do acesso à pasta. Confira a data do último backup e remova cópias antigas quando quiser liberar espaço.

Para restaurar, selecione o arquivo **.sobrou** na primeira configuração ou nos Ajustes. A restauração substitui gastos, categorias, limites, moeda, recorrências e favoritos. As preferências locais, o bloqueio e a pasta de backup não são transferidos. Faça uma cópia antes de substituir os dados. O limite por arquivo é de 16 MiB.

CSV exporta os gastos registrados. PDF resume o mês atual. Os dois formatos são para leitura, não servem para restauração e não têm senha.

## Widget e lembretes

Adicione o widget Sobrou na tela inicial e ajuste a altura para exibir mais informações. Ocultar o saldo ou ativar o bloqueio também esconde os valores no widget. A atualização pode levar alguns instantes.

Em **Ajustes → Notificações**, escolha os avisos. Eles são verificados periodicamente e podem atrasar conforme a economia de bateria do Android.

## Do seu jeito

Escolha o tema claro ou escuro, uma das quatro paletas e a visualização do limite em barra ou círculo. Escolha entre dez idiomas e seis moedas em **Ajustes**. Ao trocar de moeda, confira a taxa e o horário antes de confirmar. Todos os gastos e limites, inclusive os antigos, serão convertidos pela mesma taxa e arredondados a duas casas. A troca exige internet e uma cotação do dia. Também é possível criar categorias com nome, ícone e cor.

## Privacidade e atualizações

Seus registros ficam no aparelho. Você pode ocultar os valores no **Início** e ativar o bloqueio por biometria ou credencial do celular em **Ajustes**.

Para manter o histórico, instale a nova versão sobre a anterior. Antes de desinstalar ou limpar os dados, guarde uma cópia protegida por senha fora do app.

O Sobrou consulta o GitHub a cada 12 horas, conforme a disponibilidade da rede e do Android. A consulta não envia gastos, notas nem saldos. Você decide quando instalar a atualização e pode desativar os avisos e a consulta em **Ajustes → Sobre → Buscar atualizações**.

[Mais sobre privacidade](PRIVACIDADE.md) · [Guia para desenvolvedores](CONTRIBUTING.md)

### Envio manual para a nuvem

1. Em **Ajustes → Dados e backup → Enviar backup para a nuvem**, crie e confirme a senha. Guarde a senha separadamente.
2. Escolha Google Drive, OneDrive ou MEGA, conforme os aplicativos instalados que aceitem o arquivo. Confira a conta e a pasta, conclua o envio e verifique o arquivo no serviço. Se o serviço não aparecer, use **Criar backup** e envie o arquivo pelo próprio serviço.
3. Para restaurar, baixe o arquivo .sobrou e abra a opção de restauração. A restauração substitui os dados atuais.

Este envio é manual e não altera a data de backup no Sobrou. A cópia semanal exige um provedor que aceite acesso permanente a uma pasta pelo seletor do Android. Compartilhar um arquivo não concede esse acesso.

### Patrocínio direto

A versão de desenvolvimento mostra um anúncio de exemplo em Ajustes. Para vender o espaço por um valor fixo, combine o prazo e o texto com o patrocinador. Preencha `sponsor_text` em `app/androidApp/src/main/res/values/sponsor.xml` e gere uma versão de produção. Vazio, o campo oculta o anúncio. A troca ou remoção requer nova distribuição e versões antigas conservam a mensagem. Não há pagamento automático, contagem de impressões ou integração com redes de anúncios.

### Verificação em aparelho de teste

Use dados fictícios. Confira a política offline em Ajustes, compare o anúncio nas versões debug e release e envie um backup ao Drive. Cancele uma vez e verifique que a data não mudou. Repita até concluir, baixe em outro aparelho de teste e tente uma senha errada antes de restaurar com a correta. Confira despesas, notas e limites e teste a cópia semanal em uma pasta compatível.
