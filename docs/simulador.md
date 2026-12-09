# Testar sem um drone

## No próprio aplicativo

Toque em **Abrir simulador** na tela inicial ou em **Conexão**. Em **Começar no solo**, use **Comandos → Habilitar comandos**, selecione Guided, arme e peça a decolagem a 3 m. Cada etapa pede confirmação. Em **Começar em voo**, o Solo aparece a cerca de 22 m da origem. Peça retorno e acompanhe o marcador e a distância no painel. Ao chegar à origem, o modelo desce e desarma. Escolha **Conexão → Encerrar simulação** para sair.

O modelo de treino é simples, funciona sem rede e não representa vento, obstáculos nem a dinâmica completa do veículo. Os dados de posição são fictícios. A câmera depende do equipamento.

## Teste completo com o Galaxy e ArduCopter SITL

Na versão 0.2.0, o teste de integração aciona **os botões e os diálogos do app instalado**, aguarda cada mudança de modo e lê a altitude e o estado dos motores no retorno. Um processo do ArduCopter 4.7.3 roda no PC. O teste Android dispõe de um rádio virtual em UDP de loopback. O ADB transporta os datagramas por USB. A ponte e o teste instrumentado ficam fora do APK e do AAB de distribuição.

1. Obtenha e verifique o executável SITL e o `copter.parm` conforme [o roteiro de validação](validacao.md#reproduzir-a-simulação-completa).
2. Na raiz do projeto em Linux ou WSL, inicie a ponte. Ela abre o simulador somente depois da conexão e encerra o processo ao terminar.

   ```sh
   python3 tools/phone_sitl.py /caminho/arducopter /caminho/copter.parm
   ```

3. Em outro terminal, conecte um telefone de teste ao ADB. No Windows use `gradlew.bat`. A opção `--no-rebind` preserva um eventual túnel preexistente.

   ```sh
   ./gradlew assembleDebug assembleDebugAndroidTest
   adb -d install -r app/build/outputs/apk/debug/app-debug.apk
   adb -d install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
   adb -d reverse --no-rebind tcp:39861 tcp:39861
   adb -d shell am instrument -w -e class org.soloestacao.app.PhoneSitlTest -e sitl true org.soloestacao.app.test/androidx.test.runner.AndroidJUnitRunner
   adb -d reverse --remove tcp:39861
   ```

O resultado esperado é `OK (1 test)`. Consulte os passos do ensaio com `adb -d logcat -d -s SoloBench:I`. Se interromper o teste, remova o túnel e encerre a ponte. O teste espera o filtro de posição estabilizar e mantém as verificações de armamento do firmware.
