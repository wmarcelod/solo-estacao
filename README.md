# Solo Estação

Aplicativo Android independente para o **3DR Solo**. O celular se conecta ao Wi-Fi do rádio original para receber telemetria, abrir a câmera e enviar comandos ao piloto automático. A interface está em português e inclui um simulador offline.

**Versão experimental 0.4.0.** O novo visor foi ensaiado no emulador Android 15 com vídeo H.264 e rádio simulado. A versão 0.3.0 também foi testada em um Galaxy S25 Ultra com Android 17. A conexão com um conjunto físico de rádio, Solo e GoPro e o voo real ainda precisam de validação. Comece pelo [teste de bancada](docs/validacao.md#primeiro-teste-com-o-solo).

## Demonstração

Veja uma foto e o início e o fim de uma gravação no simulador do Solo Estação. O botão vermelho vira um quadrado e o visor mostra **REC** quando a GoPro virtual confirma que está gravando.

[![Demonstração animada do visor em paisagem. Os controles da GoPro ficam à direita e os instrumentos de voo ficam no rodapé.](docs/demo/visor-0.4.0.webp)](docs/demo/visor-0.4.0.mp4)

[Abrir o vídeo em MP4 (11 s)](docs/demo/visor-0.4.0.mp4) · [Ver uma imagem estática do visor](docs/visor-paisagem.jpg)

**Para experimentar no celular**, toque em **Abrir simulador → Começar em voo → Ver câmera**. O simulador funciona offline. A paisagem é um clipe fictício e os disparos de teste não criam arquivos no cartão.

### Outras telas

| Painel de voo | Visor em retrato | Comandos de voo |
| --- | --- | --- |
| [![Painel com altura, bateria e posição do Solo em relação à origem](store/pt-BR/voo.png)](store/pt-BR/voo.png) | [![Visor em retrato com a opção de preencher a tela e o aviso de corte](store/pt-BR/gopro.png)](store/pt-BR/gopro.png) | [![Tela de comandos do simulador com opções de manter posição, voltar para casa e pousar](store/pt-BR/comandos.png)](store/pt-BR/comandos.png) |

Toque em uma captura para ampliá-la. Veja também o [painel com a telemetria expandida](store/pt-BR/telemetria.png) e o [roteiro de teste no simulador](docs/simulador.md).

## O que dá para fazer

| Função | Comportamento |
| --- | --- |
| Painel | Distância até a origem, altura relativa, modo e bateria. A vista local mostra posição, rumo e trajetória. Mais dados reúne GPS, tensão, velocidade, tempo de armamento observado e sinal de Wi-Fi, quando disponível. Um traço indica leitura indisponível. |
| Preparar a decolagem | Selecionar Guided, armar e pedir decolagem a 3 m em três ações separadas. O piloto automático pode recusar cada ação. |
| Durante o voo | Pedir Loiter para manter a posição, RTL para retornar à origem configurada ou Land para pousar no local. O painel acompanha a mudança de modo e o estado dos motores. |
| Vídeo | O [visor em tela cheia](docs/visor.md) recebe H.264 do rádio. Mostra o quadro inteiro por padrão, com opções de preenchimento com corte e grade de terços. Avisa se a imagem parar. |
| GoPro | Tirar foto, iniciar e parar a gravação na câmera pelo gimbal. O estado de gravação vem da GoPro. Os controles funcionam também na vista de posição e no simulador. |
| Demonstração | Experimentar os comandos, confirmar ou cancelar e acompanhar um pouso simulado sem abrir conexões. |

A pilotagem direcional usa os sticks do rádio. Esta versão não implementa Smart Shots, gravação no celular, ajustes de exposição ou resolução da GoPro, mapas de ruas ou de satélite, missões por pontos ou atualização de firmware.

## Como usar

1. Para conhecer o app, toque em **Abrir simulador** e escolha **Começar no solo** ou **Começar em voo**. O indicador **Simulador** identifica os dados fictícios.
2. Para usar o equipamento, feche outros apps de voo no celular. Ligue o rádio e o Solo, aguarde o pareamento e conecte o celular ao Wi-Fi **SoloLink_…**. Se o Android avisar que a rede está sem internet, mantenha a conexão.
3. Abra **Conexão → Conectar ao rádio**. No Android 17, permita o acesso à rede local quando solicitado. O indicador **Conectado** aparece depois que o app recebe uma mensagem válida do piloto automático.
4. Confira os dados com o visor do rádio. Para ver a câmera, use **Voo → Ver câmera**. Para fotografar ou filmar, use os botões na lateral do visor ou na seção **GoPro**. Para enviar um comando de voo, use **Comandos → Habilitar comandos**, toque na ação e leia a confirmação.
5. Para encerrar, toque em **Conexão → Desconectar**. Sair do aplicativo ou perder o sinal bloqueia os comandos. O aplicativo não ordena pouso ao fechar. Se um comando não for confirmado, confira o rádio antes de repeti-lo.

O rádio deve permanecer disponível. O modo RTL usa o ponto de origem e os parâmetros de retorno do piloto automático. O aviso de modo RTL confirma que o modo foi ativado. A chegada à origem e o pouso são etapas posteriores.

## Compilar

Use JDK 17 ou 21, Android SDK Platform **37.0** e Build Tools **36.0.0**. O mínimo configurado para instalar o app é Android 8.0 (API 26). O visor desta versão foi verificado em emulador Android 15 (API 35). A versão 0.3.0 foi verificada também em aparelho com Android 17 (API 37).

Abra a pasta no Android Studio ou execute na raiz do repositório:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug bundleRelease
```

Em Linux ou macOS:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug bundleRelease
```

O APK de teste fica em `app/build/outputs/apk/debug/app-debug.apk`. Para instalar em um telefone conectado pelo ADB, use `adb install -r app/build/outputs/apk/debug/app-debug.apk`. O identificador é `org.soloestacao.app` e permite instalar o projeto ao lado do Solex. Se uma instalação anterior tiver sido assinada por outra chave, o Android recusará a atualização.

## Publicar no GitHub

O repositório inclui o Gradle Wrapper, testes, licença e um workflow de GitHub Actions. Ao enviar a árvore do projeto, mantenha a pasta oculta `.github`. O workflow compila o app e disponibiliza um APK de teste e um Android App Bundle de release sem assinatura como artefatos. A execução local equivalente foi verificada.

Para distribuir uma versão de uso contínuo, gere um APK **release** assinado com sua própria chave em **Build → Generate Signed Bundle / APK** no Android Studio. Guarde a chave fora do Git e use a mesma chave nas atualizações. Para gerar somente o APK de release sem assinatura, execute `./gradlew assembleRelease`.

## Documentação

- [Visor de voo e referências de interface](docs/visor.md)
- [Controles da GoPro, simulador e teste de bancada](docs/gopro.md)
- [O que o Solex mostra durante o voo e o que entrou nesta versão](docs/solex.md)
- [Como testar com o simulador offline e com ArduCopter no PC](docs/simulador.md)
- [Materiais e pendências para o Google Play](store/README.md)
- [Protocolo, rede e limites dos comandos](docs/protocolo.md)
- [Resultados dos testes, reprodução e roteiro de bancada](docs/validacao.md)
- [Licença MIT](LICENSE) e [créditos de terceiros](NOTICE.md)

