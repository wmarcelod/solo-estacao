# Validação

## Versão 0.4.0

Android 15 (API 35), emulador de telefone. Os testes instrumentados do visor verificam que a imagem muda entre quadros, que a grade e o enquadramento funcionam, que o visor alterna entre retrato e paisagem durante a gravação simulada e que o retorno ao painel preserva o estado da GoPro. Um segundo ensaio abre o receptor TCP/UDP de vídeo em loopback, envia H.264 sintético, lê pixels da superfície do Android, interrompe os pacotes e retoma a transmissão. O teste exige que o quadro congelado seja ocultado e a recuperação aconteça na mesma instância do visor. A simulação não mede latência do conjunto físico.

Passaram 32 testes locais e 7 testes instrumentados de interface, câmera e transporte. Um oitavo teste instrumentado, ligado ao ArduCopter 4.7.3 SITL e ao gimbal virtual, confirmou uma foto, o início e a parada da gravação. O conjunto físico e a latência de vídeo no rádio continuam pendentes.

## Versão 0.3.0

| Ambiente | Verificação | Resultado |
| --- | --- | --- |
| JVM, protocolo e comandos | 23 testes com vetores independentes do pymavlink, CRC, comandos, estado, dados vencidos, rejeição, timeout e transporte UDP | Passaram |
| JVM, GoPro | 6 testes de captura, conversão de modo, recusa, perda de sinal, mensagens de origem incorreta e modelo de câmera offline | Passaram |
| JVM, vídeo | 3 testes de NALs simples e fragmentados, perda de pacotes e quadros inválidos | Passaram |
| Galaxy S25 Ultra, Android 17 | 5 testes instrumentados. A câmera offline disparou uma foto, iniciou e parou uma gravação com os comandos de voo bloqueados. A interface foi verificada na orientação horizontal e em tema noturno e permitiu cancelar e confirmar um pouso em demonstração. Um rádio simulado em loopback recebeu o quadro RTL e respondeu ao mesmo socket. O decodificador exibiu quadros de um clipe RTP/H.264 sintético a 720p. | Passaram |
| Galaxy S25 Ultra por USB e ArduCopter 4.7.3 SITL | Um sexto teste usou os botões e as confirmações do APK no telefone. No voo simulado a cerca de 3 m, o gimbal virtual recebeu uma foto, um início e uma parada de gravação. A telemetria confirmou Loiter e a entrada em RTL, depois Land e desarme. Cortar a telemetria simulada bloqueou os comandos. [Como reproduzir](simulador.md) | Passou |
| ArduCopter 4.7.3 SITL | O núcleo de comunicação Java identificou o piloto automático, mudou para Guided, armou, pediu decolagem a 3 m e recebeu a altitude. Depois solicitou Loiter, RTL e Land. Os motores se desarmaram ao fim do pouso. | Confirmado por telemetria |
| Android Gradle Plugin | Compilação do APK debug, APK de testes, AAB release sem assinatura e lint | Passou. O lint registrou oito avisos e nenhum erro |
| Rádio, drone e câmera físicos | Rádio SoloLink, firmware original e variantes OpenSolo, recepção de vídeo real, atraso de imagem, alcance e voo | **Pendentes** |

A simulação usou o mesmo código `Mav`, `Flight` e `SoloLink` do APK. O teste instrumentado de vídeo usou o desfragmentador e o decodificador do aplicativo. A rede local da aeronave, a negociação TCP com o rádio e o comportamento físico de cada firmware ainda precisam de teste de bancada. No ensaio de RTL, a mudança para o modo de retorno foi confirmada; em seguida o teste pediu Land. Não foi ensaiada uma trajetória horizontal de volta à origem.

## Primeiro teste com o Solo

1. **Retire as hélices** antes de ligar o conjunto. Deixe os comandos do aplicativo bloqueados durante o teste de bancada.
2. Ligue o rádio e o drone, aguarde o pareamento e compare o estado inicial no visor do rádio. Feche Solex, Tower e outros apps de voo que possam ocupar as portas.
3. Conecte o telefone à rede do rádio e abra **Conexão → Conectar ao rádio**. Aceite a permissão de rede local. Registre versões de Android, rádio e firmware antes de atribuir um resultado a um modelo.
4. Confira o indicador **Conectado**, modo, estado dos motores, bateria e GPS. Sem um fix GPS adequado em ambiente fechado, o app deve indicar essa condição. Um traço significa leitura indisponível ou antiga.
5. Com a saída HDMI da câmera conectada, toque em **Ver câmera**. Verifique se o movimento aparece na tela. O painel avisa quando a imagem fica interrompida.
6. Confira os comandos e os arquivos no cartão conforme [o teste de bancada da GoPro](gopro.md#quando-estiver-com-o-solo).
7. Ainda sem hélices, desligue o Wi-Fi do telefone e confirme o bloqueio. Ao reconectar, a habilitação anterior não deve retornar. Encerre o teste sem armar os motores.

Uma divergência entre rádio e aplicativo deve ser investigada antes de usar comandos em voo. A proteção contra perda de link continua sob responsabilidade do firmware e da configuração do veículo.

## Se não houver conexão

- **Buscando rádio** pode significar que o telefone ainda usa outro Wi-Fi, que o rádio não pareou com o Solo ou que ainda não chegou um HEARTBEAT válido.
- Se a porta **14550** estiver ocupada, encerre outros apps de voo e reconecte. Para porta de vídeo ocupada, feche também os outros visualizadores.
- No Android 17, confira **Configurações → Aplicativos → Solo Estação → Permissões** se o acesso a dispositivos próximos ou rede local foi negado.
- Endereços personalizados e redes de roteadores intermediários ficam fora da configuração desta versão. O app procura o rádio original em `10.1.1.1`.
- Se o modo mudou mas o comando ficou sem confirmação, confira o visor do rádio e a mensagem do piloto automático. Não repita um comando apenas porque a resposta demorou.

## Reproduzir os testes Android

Na raiz do repositório, com o SDK e um JDK configurados:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug bundleRelease
./gradlew connectedDebugAndroidTest
```

A segunda linha requer um Android de teste conectado ao ADB. Os testes instrumentados usam o modo de demonstração, a interface de loopback e um vídeo sintético. Não solicitam comandos a uma aeronave. Use `gradlew.bat` no Windows.

Os vetores MAVLink já estão em `app/src/test/resources`. Para regenerá-los, execute `python -m pip install pymavlink==2.4.49` em um ambiente virtual e `python tools/make_vectors.py`. Para gerar um novo clipe sintético de teste, instale FFmpeg com libx264 e execute `python tools/make_video_fixture.py`. A compilação normal não precisa dessas ferramentas.

## Reproduzir a simulação completa

Em Linux x86-64 ou WSL, com um JDK 17+ e `curl`, execute na raiz:

```sh
set -eu
tmp=$(mktemp -d)
curl -fLsS https://firmware.ardupilot.org/Copter/stable-4.7.3/sitl/arducopter -o "$tmp/arducopter"
curl -fLsS https://raw.githubusercontent.com/ArduPilot/ardupilot/d9c5097c3d8333435712ffed86bca8ce00c4bb46/Tools/autotest/default_params/copter.parm -o "$tmp/copter.parm"
echo "394e6db5978253cc7c727a70a2a047ada07dc569c25054dfff7005d7c8c7ce4e  $tmp/arducopter" | sha256sum -c -
echo "5e01345b45d1c6190b28bece5638bbdd4cf1cce35e05bbbf480ab24d2b51aa0e  $tmp/copter.parm" | sha256sum -c -
chmod +x "$tmp/arducopter"
src=app/src/main/java/org/soloestacao/app
javac --release 17 -encoding UTF-8 -d "$tmp" "$src/Mav.java" "$src/GoPro.java" "$src/Track.java" "$src/Flight.java" "$src/SoloLink.java" tools/SitlCheck.java
java -cp "$tmp" org.soloestacao.app.SitlCheck "$tmp/arducopter" "$tmp/copter.parm"
```

O teste inicia uma instância nova do simulador e usa UDP em `127.0.0.1`. Aguarda a estimativa de posição e encerra o processo ao terminar. O binário SITL e os parâmetros do ArduPilot são obtidos separadamente e não são redistribuídos no APK ou neste repositório.

