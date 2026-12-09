# Preparação para o Google Play

A versão 0.4.0 usa o identificador `org.soloestacao.app`, versionCode 4 e targetSdk 37. O Android App Bundle de release foi gerado sem assinatura. O pacote instalável para teste é o APK de debug, com chave de teste. Não se inclui nenhuma chave de upload ou de distribuição.

## Materiais preparados

- [Nome, descrição, notas e acesso para revisão](pt-BR/ficha.md)
- [Minuta de política de privacidade](privacidade.md)
- [Ícone de 512 × 512](pt-BR/icon.png) e [imagem de destaque de 1024 × 500](pt-BR/feature.png)
- [Visor da GoPro com enquadramento ampliado](pt-BR/gopro.png), [tela de voo](pt-BR/voo.png), [telemetria](pt-BR/telemetria.png) e [comandos](pt-BR/comandos.png). Capturas da interface do próprio Solo Estação no modo de simulação, em formato vertical, com resoluções de 1080 × 1920 e 1080 × 2272.

## Antes do envio

1. Confirme nome, identificador e contato público do desenvolvedor. O nome do pacote é permanente na loja. Confira a disponibilidade na sua conta.
2. Complete o contato da política, publique o texto em URL acessível e revise também a informação de privacidade no app. Compare as declarações de Segurança dos dados com o comportamento da versão que será enviada.
3. No Android Studio, use **Build → Generate Signed Bundle / APK → Android App Bundle** e assine com a sua chave de upload. Guarde a chave e as credenciais fora do Git. O comando `./gradlew bundleRelease` sem configuração de chave gera um AAB **sem assinatura**. Não envie o APK de debug como release.
4. Configure a ficha, a classificação indicativa, o acesso para revisão e as declarações aplicáveis no Play Console. Inicie pelo teste interno. Para contas pessoais criadas depois de 13/11/2023, confirme se é exigido o teste fechado com pelo menos 12 participantes inscritos continuamente por 14 dias antes de solicitar acesso à produção.
5. Antes de divulgar compatibilidade em voo, valide o rádio SoloLink, o vídeo da GoPro e o comportamento em hardware real. O simulador cobre a comunicação e os comandos, mas não o enlace sem fio do conjunto nem a dinâmica física específica do seu drone.

A assinatura, o envio, o teste da loja e a aprovação estão pendentes. Não foi criada nenhuma listagem pública.

## Documentação oficial

[Android App Bundle](https://developer.android.com/guide/app-bundle) · [Criar o app no Play Console](https://support.google.com/googleplay/android-developer/answer/9859152) · [Teste para contas pessoais novas](https://support.google.com/googleplay/android-developer/answer/14151465) · [Segurança dos dados](https://support.google.com/googleplay/android-developer/answer/10787469) · [Política de dados do usuário](https://support.google.com/googleplay/android-developer/answer/10144311)
