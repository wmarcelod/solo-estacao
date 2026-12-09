# Como o telefone se comunica com o Solo

## Telemetria e comandos

O aplicativo seleciona uma interface Wi-Fi já conectada com IPv4 na faixa original `10.1.1.x`. Ele associa o socket àquela rede com a API `Network.bindSocket` do Android. Assim, a telemetria pode usar a rede do rádio enquanto o telefone mantém dados móveis. Não precisa de serviços 3DR, conta, localização do telefone ou acesso à internet durante o uso.

O rádio fica em `10.1.1.1`. O app escuta no endereço Wi-Fi local, porta UDP **14550**. O primeiro HEARTBEAT válido de um quadricóptero ArduPilot, componente 1, identifica o piloto automático. Os comandos voltam ao endereço **e à porta de origem** daquele fluxo. O encaminhador do rádio usa um socket por destino. Há suporte a vários quadros MAVLink no mesmo datagrama.

A recepção aceita MAVLink 1 e mensagens MAVLink 2 sem assinatura, incluindo truncamento de zeros no fim do payload e verificação de CRC. Os comandos são emitidos em MAVLink 1 para a geração original do Solo. O app não negocia assinatura nem tenta usar conexões que a exijam. Os IDs do emissor são sistema 255 e componente 190. A telemetria GPS vem do drone.

| Ação | Mensagem | Como o resultado é observado |
| --- | --- | --- |
| Guided / Loiter / RTL / Land | SET_MODE, modos Copter 4 / 5 / 6 / 9 | O HEARTBEAT passa a indicar o modo pedido. |
| Armar | COMMAND_LONG, comando 400, operação normal | O bit de armado aparece no HEARTBEAT. |
| Decolar | COMMAND_LONG, comando 22, altitude relativa pedida de 3 m | O app verifica subida em Guided, com motores armados e altitude relativa de pelo menos 2,5 m. |

O envio começa bloqueado. Não há fila persistente, repetição automática, armamento forçado, override de RC nem alterações de parâmetros. Um ACK de aceitação não encerra sozinho a confirmação. Quando falta HEARTBEAT por 3,5 s, a sessão perde a autorização e os valores antigos deixam de ser exibidos. Depois de reconectar, o operador precisa habilitar os comandos novamente.

Guided pelo app prepara uma decolagem a partir do solo. Armar exige Guided, estado de espera, GPS 3D, bateria recente de pelo menos 25%, posição recente, velocidade horizontal até 0,8 m/s e altitude relativa próxima ao solo (até 1 m em módulo). A decolagem exige ainda armamento confirmado pelo próprio app nos últimos 30 s. Esses filtros são verificações do aplicativo. As verificações do firmware também se aplicam. O comando de pouso permanece disponível com motores armados e HEARTBEAT recente mesmo se a leitura de GPS ou bateria ficar indisponível. Use o rádio se o celular perder o enlace.

## Origem e sinal

A vista local usa GLOBAL_POSITION_INT para a posição e o rumo da aeronave. O ponto de retorno só é exibido quando chega HOME_POSITION. A distância é horizontal. A trilha recente fica na memória e não contém mapas de terceiros. O valor de sinal vem do Android quando a rede Wi-Fi informa RSSI. Ele descreve o trecho entre telefone e rádio. O estado do enlace com o piloto automático é acompanhado pelos HEARTBEAT recebidos.

## Câmera

A tela abre uma conexão TCP com `10.1.1.1:5502` e escuta H.264 em RTP na porta UDP **5600**, payload 96. O rádio usa a conexão TCP para identificar o destino do vídeo. O receptor trata NALs simples, STAP-A e FU-A, descarta imagens incompletas e aguarda outro quadro-chave quando perde pacotes. O decodificador usa a API MediaCodec do Android. Fechar a câmera libera as portas. Firmware com endereço, serviço ou protocolo de vídeo alterado pode exigir adaptação.

A imagem HDMI e os comandos de captura são independentes. Veja [protocolo de foto e gravação](gopro.md#protocolo).

## Referências públicas

- [Guia da 3DR sobre MAVLink no Solo](https://3drobotics.github.io/solodevguide/concept-dronekit.html)
- [Encaminhador de telemetria do rádio OpenSolo](https://github.com/OpenSolo/OpenSolo/blob/5b745243a2d88691ccd045e7238742431c668a5a/sololink/flightcode/telem_ctrl/telem_ctrl.cpp)
- [Implementação histórica dos comandos do piloto automático Solo](https://github.com/OpenSolo/ardupilot-solo/blob/60d270bbaa949bf90cb90d7a27ca3d2c09c11b90/ArduCopter/GCS_Mavlink.pde)
- [Mensagens comuns do MAVLink](https://mavlink.io/en/messages/common.html) e [modos de voo do ArduPilot](https://ardupilot.org/dev/docs/mavlink-get-set-flightmode.html)
- [Pipeline de vídeo da 3DR](https://3drobotics.github.io/solodevguide/concept-video.html) e [servidor de aplicativos do rádio](https://github.com/OpenSolo/OpenSolo/blob/5b745243a2d88691ccd045e7238742431c668a5a/sololink/flightcode/python/app_server.py)
- [Permissão de rede local no Android 17](https://developer.android.com/privacy-and-security/local-network-permission)

