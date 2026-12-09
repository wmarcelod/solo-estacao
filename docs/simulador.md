# Testar sem um drone

## No próprio aplicativo

Toque em **Abrir simulador** na tela inicial ou em **Conexão**. Em **Começar no solo**, use **Comandos → Habilitar comandos**, selecione Guided, arme e peça a decolagem a 3 m. Cada etapa pede confirmação. Em **Começar em voo**, o Solo aparece a cerca de 22 m da origem. Peça retorno e acompanhe o marcador e a distância no painel. Ao chegar à origem, o modelo desce e desarma. Escolha **Conexão → Encerrar simulação** para sair.

O modelo de treino é simples, funciona sem rede e não representa vento, obstáculos nem a dinâmica completa do veículo. Os dados de posição são fictícios. No painel, **Ver câmera** abre o visor com um clipe aéreo fictício. **Tirar foto**, **Iniciar gravação** e **Parar gravação** funcionam no simulador. O contador registra os disparos simulados. Nenhum arquivo de imagem ou vídeo é criado.

## Teste completo com o Galaxy e ArduCopter SITL

Na versão 0.3.0, o teste de integração aciona **os botões e os diálogos do app instalado**, aguarda cada mudança de modo e lê a altitude e o estado dos motores no retorno. Um processo do ArduCopter 4.7.3 roda no PC. O teste Android dispõe de um rádio virtual em UDP de loopback. O ADB transporta os datagramas por USB. O gimbal virtual usa um codificador independente (pymavlink) e registra cada disparo, início e fim de gravação durante o voo simulado. A ponte e o teste instrumentado ficam fora do APK e do AAB de distribuição.

1. Obtenha e verifique o executável SITL e o `copter.parm` conforme [o roteiro de validação](validacao.md#reproduzir-a-simulação-completa).
2. Na raiz do projeto em Linux ou WSL, inicie a ponte. Ela abre o simulador somente depois da conexão e encerra o processo ao terminar.

   ```sh
   python3 -m venv .venv
   .venv/bin/python -m pip install pymavlink==2.4.49
   .venv/bin/python tools/phone_sitl.py /caminho/arducopter /caminho/copter.parm --gopro
   ```

3. Em outro terminal, conecte um telefone de teste ao ADB. No Windows use `gradlew.bat`. A opção `--no-rebind` preserva um eventual túnel preexistente.

   ```sh
   ./gradlew assembleDebug assembleDebugAndroidTest
   adb -d install -r app/build/outputs/apk/debug/app-debug.apk
   adb -d install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
   adb -d reverse --no-rebind tcp:39861 tcp:39861
   adb -d shell am instrument -w -e class org.soloestacao.app.PhoneSitlTest -e sitl true -e gopro true org.soloestacao.app.test/androidx.test.runner.AndroidJUnitRunner
   adb -d reverse --remove tcp:39861
   ```

O resultado esperado é `OK (1 test)`. O terminal do gimbal deve indicar, uma vez cada, `photo #1`, `recording started` e `recording stopped`. O teste também verifica que fotografar fica desativado durante uma gravação. Para repetir só o voo, omita `--gopro` e `-e gopro true`. Consulte os passos do ensaio com `adb -d logcat -d -s SoloBench:I`. Se interromper o teste, remova o túnel e encerre a ponte. O teste espera o filtro de posição estabilizar e mantém as verificações de armamento do firmware.
