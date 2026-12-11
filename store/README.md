# Preparação para o Google Play

A versão 0.4.0 usa o identificador `org.soloestacao.app`, versionCode 4 e targetSdk 37. Sem configuração de chave, o Android App Bundle de release é gerado sem assinatura. O pacote instalável para teste é o APK de debug, com chave de teste. Não se inclui nenhuma chave de upload ou de distribuição.

## Materiais preparados

- [Nome, descrição, notas e acesso para revisão](pt-BR/ficha.md)
- [Política de privacidade](privacidade.md), com [versão em HTML para publicação](../docs/privacidade.html)
- [Respostas para o Play Console](play-console.md): segurança dos dados, classificação, público-alvo, anúncios e acesso para revisão
- [Ícone de 512 × 512](pt-BR/icon.png) e [imagem de destaque de 1024 × 500](pt-BR/feature.png)
- [Visor da GoPro com enquadramento ampliado](pt-BR/gopro.png), [tela de voo](pt-BR/voo.png), [telemetria](pt-BR/telemetria.png) e [comandos](pt-BR/comandos.png). Capturas da interface do próprio Solo Estação no modo de simulação, em formato vertical, em PNG de 24 bits sem transparência. Três têm 1080 × 1920. A da GoPro tem 1136 × 2272, com faixas laterais pretas para caber na proporção máxima de 2:1.

## Antes do envio

1. Confirme nome, identificador e contato público do desenvolvedor. O nome do pacote é permanente na loja. Confira a disponibilidade na sua conta.
2. Publique a página `docs/privacidade.html` em URL acessível (GitHub Pages) e revise também a informação de privacidade no app. Compare as declarações de Segurança dos dados com o comportamento da versão que será enviada.
3. Assine o AAB com a sua chave de upload. No Windows, o caminho curto é dar dois cliques em `scripts\gerar-aab.cmd`: ele acha o JDK do Android Studio e o SDK, cria a chave em `%USERPROFILE%\solo-estacao-upload\upload.jks` na primeira vez (o `keytool` pede a senha), gera o AAB, confere a assinatura e copia o arquivo para essa mesma pasta. A senha só vale para aquela janela. Faça backup do `upload.jks` e da senha. Para fazer à mão: Copie `keystore.properties.example` para `keystore.properties` na raiz (o Git ignora esse arquivo) e preencha caminho, senhas e alias, ou defina `SOLO_UPLOAD_STORE_FILE`, `SOLO_UPLOAD_STORE_PASSWORD`, `SOLO_UPLOAD_KEY_ALIAS` e `SOLO_UPLOAD_KEY_PASSWORD`. Depois rode `./gradlew bundleRelease`. O arquivo sai em `app/build/outputs/bundle/release/app-release.aab`. Guarde a chave fora do Git. Sem essas configurações o AAB sai **sem assinatura**. Não envie o APK de debug como release.
4. Configure a ficha e as declarações no Play Console com as respostas de `play-console.md`. Inicie pelo teste interno. Para contas pessoais criadas depois de 13/11/2023, confirme se é exigido o teste fechado com pelo menos 12 participantes inscritos continuamente por 14 dias antes de solicitar acesso à produção.
5. Antes de divulgar compatibilidade em voo, valide o rádio SoloLink, o vídeo da GoPro e o comportamento em hardware real. O simulador cobre a comunicação e os comandos, mas não o enlace sem fio do conjunto nem a dinâmica física específica do seu drone.

A assinatura, o envio, o teste da loja e a aprovação estão pendentes. Não foi criada nenhuma listagem pública.

## Documentação oficial

[Android App Bundle](https://developer.android.com/guide/app-bundle) · [Criar o app no Play Console](https://support.google.com/googleplay/android-developer/answer/9859152) · [Teste para contas pessoais novas](https://support.google.com/googleplay/android-developer/answer/14151465) · [Segurança dos dados](https://support.google.com/googleplay/android-developer/answer/10787469) · [Política de dados do usuário](https://support.google.com/googleplay/android-developer/answer/10144311)
