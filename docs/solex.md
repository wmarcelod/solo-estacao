# O que o Solex mostra durante o voo

A referência desta revisão foi o **Solex Android 2.4.2**, pacote `com.fognl.solex`, build 242. O APK instalado foi lido por ADB e aberto em um emulador Android limpo. A tela de voo recebeu dados de um ArduCopter simulado. Não houve voo físico, uso de conta pessoal no emulador nem incorporação de código, imagens ou layouts do Solex.

| Parte da tela | Observação no Solex | Decisão no Solo Estação 0.2.0 |
| --- | --- | --- |
| Entrada | Orientação horizontal, imagem aérea de fundo, barra de título verde e botões escuros sobre a imagem. A faixa de conexão identifica o veículo e o Wi-Fi. | Entrada curta com conexão ao rádio ou simulador offline. Usa ilustração própria e acompanha o tema claro ou escuro do Android. |
| Faixa de voo | Na simulação, a barra preta trazia distância, altitude, modo no centro, bateria e indicador de sinal. Ficava visível sobre o mapa em tela cheia. | Distância até a origem, altura relativa, modo e bateria permanecem acima da posição ou do vídeo. O sinal Wi-Fi do celular até o rádio aparece nos detalhes se o Android fornecer uma leitura. |
| Mapa e câmera | No ensaio sem vídeo, a área central era um mapa MapLibre com menu lateral para seguir o drone, mostrar trajetória e escolher camadas. A opção satélite estava visível. As imagens de terreno não carregaram no emulador. | Vista local com norte para cima, escala em metros, rumo do drone, origem e traço recente. Funciona offline. A câmera pode ocupar a mesma área. Não há ruas, satélite nem provedor de mapas. |
| Dados adicionais | O layout da barra secundária reserva campos para velocidade, GPS, ESC, tensão, tempo de voo e vento. A presença do campo não comprova que o firmware do Solo fornece a leitura. | **Mais dados** abre velocidade, GPS, satélites, HDOP, tensão, sinal Wi-Fi, idade da telemetria e tempo desde um armamento observado. A origem vem de HOME_POSITION. Um valor desconhecido aparece como traço. |
| Instrumentos | Ao tocar em **Telemetry**, o Solex abriu um painel lateral com atitude, células da bateria, vibração e EKF. **Controls** e **Commands** continuam em atalhos separados. | Os seis comandos do Solo Estação ficam em **Comandos** e pedem confirmação. O painel avançado de atitude, células, vibração e EKF não faz parte desta versão. |

O sinal mostrado por um aparelho no emulador não mede o alcance de um rádio físico. Da mesma forma, um relógio de armamento não é uma medida exata do tempo no ar. Se o app conectar com o drone já armado, ele deixa o relógio sem valor.

## Controles de câmera na versão 0.3.0

O [manual do Solex](https://img1.wsimg.com/blobby/go/b689825a-897a-47a9-9711-d562a5b79b57/downloads/Solex-App_User_Manual.pdf?ver=1591589258687#page=3) apresenta o disparador na tela de voo. O Solo Estação mantém dois botões no painel, um para foto e outro que muda de iniciar para parar quando a câmera informa a gravação. [Ver a captura do simulador](../store/pt-BR/gopro.png) e [como os comandos funcionam](gopro.md).

## Fontes e método

A inspeção do APK confirmou as estruturas `fragment_fly`, `fragment_fly_map`, `fragment_telem_bar` e `fragment_telemetry`. A documentação que acompanha a instalação, `assets/doc/solex_doc.html`, descreve o uso das barras, do mapa e da câmera. As observações sobre a disposição da tela também foram verificadas no app em execução. A câmera e os recursos dependentes do equipamento não foram ensaiados no Solex.

O [manual público do Solex, páginas 3 e 4](https://img1.wsimg.com/blobby/go/b689825a-897a-47a9-9711-d562a5b79b57/downloads/Solex-App_User_Manual.pdf?ver=1591589258687#page=3) explica os indicadores de voo. A [ficha do desenvolvedor no Google Play](https://play.google.com/store/apps/details?id=com.fognl.solex) descreve a preferência pelo mapa quando não há vídeo.
