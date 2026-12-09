# Visor de voo

Toque em **Ver câmera** na aba **Voo**. Em celulares, o visor abre em paisagem para acomodar o quadro da GoPro. A seta ou a miniatura **Posição** devolve o painel e restaura a orientação anterior. Em tablets, a orientação inicial acompanha o aparelho.

![Visor em paisagem no simulador](visor-paisagem.jpg)

## Durante o uso

- O disparador da câmera tira uma foto. O círculo vermelho pede o início da filmagem e vira um quadrado quando a GoPro informa que está gravando. As ações não habilitam os comandos de voo.
- O quadro inicial mantém a proporção 16:9 e exibe a imagem inteira. O botão com os quatro cantos alterna para **Preencher tela com corte**. O aviso **Com corte** permanece enquanto parte da imagem estiver fora do visor.
- Os outros dois botões mostram a grade de terços e giram o visor. Nenhuma dessas opções envia comandos ao drone.
- Altura, velocidade e distância até a origem vêm do piloto automático. A miniatura mostra a posição relativa. Leituras vencidas passam a traços. **REC** vem do gimbal e o cronômetro só começa quando o app observa o início. Perder o sinal de vídeo não interrompe a gravação no cartão.
- Se a transmissão parar, o visor cobre o último quadro e identifica a interrupção. A imagem volta quando o receptor recebe novos quadros decodificáveis. **Tentar novamente** reabre a conexão de vídeo. O operador também pode voltar à posição a qualquer momento.

## Simulador

Em **Abrir simulador → Começar em voo → Ver câmera**, toca um clipe H.264 de uma costa fictícia. O clipe é uma sequência pré-renderizada de 12 segundos e não acompanha as manobras do drone simulado. A indicação **SIMULADOR** permanece na tela. O vídeo real nunca é substituído por esse clipe. A mídia foi gerada para este projeto, com o [gerador incluído no repositório](../tools/make_demo_coast.py).

## Referências de interface

| Referência | O que orientou o desenho |
| --- | --- |
| [DJI Fly, Camera View no manual do Mini 4 Pro](https://dl.djicdn.com/downloads/DJI_Mini_4_Pro/20240115/DJI_Mini_4_Pro_User_Manual-EN.pdf#page=93) | Imagem em primeiro plano, captura na lateral e leituras de voo na borda inferior. |
| [Litchi, tela FPV](https://flylitchi.com/help) | Disparador reconhecível sobre a prévia, com estado da aeronave e enquadramento separados. |
| [QGroundControl, Fly View](https://docs.qgroundcontrol.com/Stable_V4.4/en/qgc-user-guide/fly_view/fly_view.html) | Acesso à posição a partir do vídeo e controle de grade e enquadramento. |

Foram escolhidas referências de câmera de consumo, pilotagem de terceiros e estação de solo aberta. Nenhuma interface, imagem, marca ou código desses aplicativos foi incorporado ao APK.
