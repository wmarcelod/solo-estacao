# Respostas para o Play Console

Rascunho para colar no Play Console, conferido com a versão 0.4.0 (permissões INTERNET, ACCESS_NETWORK_STATE e ACCESS_LOCAL_NETWORK, sem SDK de terceiros). Revise cada resposta se o comportamento do app mudar.

## Configurações do app

- **Nome do app:** Solo Estação
- **Idioma padrão:** Português (Brasil)
- **App ou jogo:** App
- **Gratuito ou pago:** Gratuito. Depois de publicado como gratuito, o app não pode passar a ser pago.
- **Categoria:** Ferramentas
- **E-mail de contato da ficha:** wwwmarcelod@me.com, o mesmo da política de privacidade. Fica público na ficha.
- **Site:** https://github.com/wmarcelod/solo-estacao

## Política de privacidade

URL da página publicada a partir de [docs/privacidade.html](../docs/privacidade.html). Com o GitHub Pages servindo a pasta `docs` da branch principal, o endereço fica https://wmarcelod.github.io/solo-estacao/privacidade.html. A página precisa estar no ar, sem login e sem PDF, antes do envio.

## Acesso ao app

Marque que parte das funcionalidades depende de acesso especial e cole as instruções abaixo. Não há usuário nem senha.

> Não exige login. A conexão real exige o rádio do 3DR Solo. Para revisar sem o equipamento, na abertura toque em Abrir simulador e escolha Começar em voo. Toque em Ver câmera, Tirar foto e nos controles de gravação. O simulador funciona offline e exibe um clipe de uma costa fictícia.

## Anúncios

Não, o app não contém anúncios.

## Classificação do conteúdo (questionário IARC)

- **Categoria:** Todos os outros tipos de app (utilitário, produtividade, comunicação ou outro)
- **Violência, medo, sexualidade, linguagem imprópria, substâncias controladas, humor grosseiro:** Não
- **Jogos de azar ou apostas, inclusive simulados:** Não
- **Usuários podem interagir ou trocar conteúdo entre si:** Não
- **Compartilha a localização do usuário com outras pessoas:** Não. O app mostra a posição da aeronave apenas na tela do próprio aparelho.
- **Compras digitais:** Não
- **Navegação irrestrita na internet:** Não

Resultado esperado: classificação livre.

## Público-alvo e conteúdo

- **Faixas etárias:** somente 18 anos ou mais
- **O app atrai crianças sem querer:** Não. Ícone, textos e capturas tratam de operação de drone e telemetria.

Escolher apenas 18 ou mais deixa o app fora da política Famílias.

## Segurança dos dados

- **O app coleta ou compartilha algum dos tipos de dados exigidos?** Não.

Justificativa para conferência: telemetria, posição da aeronave e vídeo chegam do rádio pela rede local e são processados só na memória do aparelho. Nada é transmitido para fora do aparelho para o desenvolvedor nem para terceiros. O Google não considera coleta o processamento que fica apenas no dispositivo. Os comandos vão para o próprio equipamento do usuário. O app não tem conta, anúncios, análise de uso nem registro de falhas de terceiros.

Com a resposta Não, o formulário não pede criptografia em trânsito nem exclusão de dados. A ficha mostra "Nenhum dado coletado" e "Nenhum dado compartilhado com terceiros".

## Outras declarações

- **ID de publicidade:** Não usa.
- **App de notícias:** Não.
- **App governamental:** Não.
- **Recursos financeiros:** Nenhum.
- **App de saúde:** Não.
- **Serviço em primeiro plano, localização em segundo plano, acesso a todos os arquivos, acessibilidade, SMS ou chamadas:** não se aplica, o app não declara essas permissões.

## Declaração futura de rede local

O Google passará a exigir uma declaração no Play Console para apps com targetSdk 37 ou superior que usam ACCESS_LOCAL_NETWORK. Pelo anúncio atual, a exigência começa em 25/08/2027. Texto sugerido para quando o formulário aparecer:

> O app se conecta ao rádio do 3DR Solo na rede Wi-Fi local para receber telemetria e vídeo e enviar comandos de voo e de câmera confirmados pelo usuário. Sem a permissão, o app não alcança o equipamento. Os dados não saem do aparelho.
