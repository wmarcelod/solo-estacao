# Fotografar e filmar com a GoPro

Na tela **Voo**, use os botões da seção **GoPro**. Eles funcionam com a posição ou com a câmera aberta e não exigem armar os motores nem habilitar os comandos de voo.

- **Tirar foto** muda a câmera para o modo foto, se necessário, e aciona o obturador uma vez. A mensagem **Disparo aceito pela GoPro** significa que o gimbal respondeu. O protocolo não informa se o cartão terminou de gravar a imagem.
- **Iniciar gravação** seleciona o modo vídeo e aciona a gravação. Quando a câmera informa que está filmando, aparece **Gravando** e o botão passa a **Parar gravação**. A foto fica indisponível durante a filmagem.
- **Parar gravação** espera a câmera informar o fim da gravação. Sair da tela de vídeo, fechar o app ou perder o enlace não envia um comando de parada. Confira a câmera se o sinal cair durante a gravação.

O cartão da GoPro é o destino das fotos e dos vídeos. O Solo Estação não pede acesso à câmera do celular ou à galeria. Não há download de mídia nem ajuste de resolução nesta versão.

## Como testar sem equipamento

Toque em **Abrir simulador → Começar no solo**. Tire uma foto, confira **Fotos simuladas**, inicie e pare uma gravação. **Ver câmera** abre o [visor](visor.md) com um clipe aéreo de treino. O contador e os controles exercitam os estados da GoPro sem criar arquivos de mídia. Há também um [ensaio de integração com o telefone, ArduCopter SITL e um gimbal virtual independente](simulador.md).

## Quando estiver com o Solo

Com as hélices retiradas, use o gimbal do Solo com uma GoPro compatível, ligada e com cartão disponível. Conecte o telefone ao rádio e compare o modo e o indicador de gravação com os da câmera. Tire uma foto, grave um clipe curto, pare e confira os dois arquivos no cartão. O HDMI transporta a imagem. Para os comandos, o gimbal precisa conseguir se comunicar com a câmera. A versão ainda não foi validada com um modelo físico de GoPro.

## Protocolo

A implementação usa o [protocolo GoPro do gimbal do Solo](https://mavlink.io/en/messages/ardupilotmega.html#GOPRO_HEARTBEAT), também usado pelo [módulo GoPro do MAVProxy](https://ardupilot.org/mavproxy/docs/modules/gopro.html). O app recebe GOPRO_HEARTBEAT (215) do componente 154 do sistema identificado e envia GOPRO_SET_REQUEST (218) ao mesmo sistema e componente. Uma troca de modo só libera o disparo depois de GOPRO_SET_RESPONSE (219) aceito e de o modo aparecer no estado da câmera. O início e o fim da gravação são confirmados pelo indicador de gravação do heartbeat. A resposta de um disparo fotográfico não contém nome de arquivo nem identificador único da operação.

O app não repete o disparo após recusa, perda de sinal ou expiração. Os botões ficam indisponíveis sem estado recente da câmera. O encaminhamento dessas mensagens pelo rádio e a mídia gravada no cartão precisam de teste com o conjunto físico.
