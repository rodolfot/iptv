# Changelog

Todas as mudanças notáveis deste projeto.

Formato baseado em [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/), versionamento [SemVer](https://semver.org/lang/pt-BR/).

## [Unreleased]

## [5.1.0] — 2026-12-23

### Added

- **Nome real dos episódios** (modelo Novo): quando o provedor só dá "S01E03", "Episódio 3" e afins, o detalhe da série e o player mostram o nome do episódio buscado na internet (TVMaze, geralmente em inglês). Só usa a série encontrada se o nome bater; fica em cache.

## [5.0.2] — 2026-12-23

### Fixed

- **Cartão "Ao vivo agora" sem guia** (modelo Novo): mostra "Ao Vivo" em cima e o nome do canal embaixo, em vez do nome do canal duas vezes.

## [5.0.1] — 2026-12-23

### Fixed

- **Início no celular deitado e no tablet** (modelo Novo): o destaque se ajusta à altura da tela, com os botões "Continuar" e "Detalhes" sempre visíveis e a primeira fileira aparecendo embaixo. Em telas baixas, a linha de informações e a sinopse ficam de fora.
- **Destaque sem imagem** (modelo Novo): no lugar das iniciais soltas no meio do banner, fica só o fundo em degradê.
- **Tablet em pé** (modelo Novo): Início, detalhe, busca e perfis usam o layout do celular (texto largo, episódios em lista), em vez da coluna estreita do layout de TV que cortava o botão "Detalhes".
- **Barra inferior** (modelo Novo, celular e tablet): vai até a borda de baixo da tela, por trás da barra de gestos, sem faixa vazia embaixo.

## [5.0.0] — 2026-12-22

### Added

- **Dois modelos de telas**: Configurações → Aparência → "Modelo de telas" escolhe entre **Novo** e **Legado** (as telas de antes, sem mudança). A troca vale na hora e é separada da paleta de cores. Quem atualiza entra no Novo e vê um aviso, uma vez só, de que pode voltar ao Legado; instalação nova não vê o aviso.
- **Início novo** (modelo Novo): destaque com o que você estava vendo ("Continuar T1E8 · faltam 20 min" ou o filme), fileiras "Continuar assistindo", "Ao vivo agora" (favoritos e recentes com o programa atual e o progresso) e "Minha lista". Sem nada assistido, um destaque de boas-vindas com Ao Vivo, Filmes e Séries.
- **Detalhe de série e de filme novos**: imagem de fundo, sinopse, botão principal "Continuar"/"Assistir", Minha lista e Favorito, temporadas em botões e episódios com progresso, "assistido" e selo "Novo" (até 7 dias).
- **Mini-guia no Ao Vivo**: ← (ou OK) no controle, ou o botão de lista no toque, abre um painel ao lado do vídeo com os canais da categoria, Favoritos e Recentes, cada um com o programa de agora e o próximo. Escolher troca de canal sem sair do vídeo; → ou Voltar fecha.
- **Busca nova**: campo grande, microfone, filtros (Tudo, Canais, Filmes, Séries) e resultados agrupados: "Ao vivo" com o programa atual e "Séries e filmes" com as capas. Antes de digitar, sugestões do histórico.
- **"Quem está assistindo?"**: com 2 perfis ou mais, aparece ao abrir o app e ao tocar no avatar. Sair de um perfil Infantil para outro pede o PIN. "Novo perfil" e "Gerenciar perfis" ficam ocultos no Infantil.
- **Início e navegação no celular**: barra inferior (Início, Ao Vivo, Filmes e séries, Busca, Minha lista), barra de cima com Configurações e avatar e segmentos Filmes|Séries e Favoritos|Lista. A barra inferior some com o teclado aberto.
- **Modo carro** (modelo Novo, central multimídia): abre sozinho no carro com o último canal ("Tocar"), as dicas do volante, o botão "Falar" e os canais favoritos (ou recentes) em blocos grandes com o programa atual. Em movimento mostra "só áudio". Ajusta-se à tela deitada ou em pé.
- **Imagem para o que veio sem imagem** (modelo Novo): série, filme ou episódio sem capa, ou com a figura genérica de "sem foto" do provedor, ganha a imagem buscada na internet pelo título (TVMaze para séries e episódios; catálogo do iTunes e Wikipédia para filmes). Só o título vai na consulta, nada do usuário. Sem resultado, usa um quadro dos primeiros minutos do próprio vídeo (≈3 min no episódio, ≈5 min no filme). Fica guardado no aparelho; o "não achou" é tentado de novo após 7 dias. No modo leve não tira quadro do vídeo.

## [4.4.0] — 2026-12-22

### Changed

- **Novo player de filmes e séries**: controles do próprio app, todos do mesmo tamanho, no lugar dos controles padrão (botão de pausa pequeno e ícones desproporcionais). Em cima: Voltar, nome da série com "T1E2 • episódio" (ou o filme) e voz. No meio: **episódio/filme anterior**, voltar 10 s, play/pausa, avançar 10 s e **próximo episódio/filme**. Embaixo: barra de tempo (no controle, ←/→ com ela selecionada; no toque, toque ou arraste) e os atalhos "Áudio e legendas" e "Mais opções". Funciona por toque, controle remoto e volante (⏮/⏭ e CH+/CH− trocam de episódio). Pausado, os controles ficam na tela. Ao Vivo continua como estava.
- **"Anterior" sempre volta ao episódio anterior** (antes, às vezes só voltava ao começo do episódio atual).
- **Aviso de próximo episódio** com "Assistir agora" e "Cancelar"; cancelado, o episódio termina e o player para em vez de avançar sozinho.

## [4.3.1] — 2026-12-22

### Changed

- **Revogação imediata do Premium**: com o app na tela (inclusive durante a reprodução), a chave é conferida no portal a cada minuto, em vez de a cada 6 h. Revogada, vencida, desvinculada ou apagada no painel, o Premium cai em até 1 minuto; reativada, volta sozinho no mesmo prazo. O vídeo em andamento não é interrompido: só os recursos Premium são bloqueados.
- **Premium offline vale por até 1 dia**: sem confirmar a chave no portal por mais de 24 h (sem internet ou com o portal fora do ar), o app fica na versão gratuita e mostra o aviso em Configurações → Premium, até conectar de novo. Atrasar o relógio do aparelho não estende o prazo. Quem atualiza ganha o prazo de 1 dia a partir da atualização. Requer o portal com o limite por aparelho em `/api/license/v1/refresh`.

## [4.3.0] — 2026-12-22

### Added

- **Organizar categorias**: segure OK numa categoria da gaveta (Ao Vivo, Filmes e Séries) para **fixar no topo** (📌, na ordem em que foram fixadas) ou **ocultar**. As ocultas voltam em Configurações → Catálogo → "Mostrar categorias ocultas". Ocultar a categoria aberta passa para a próxima. Vale para o aparelho.
- **Lembretes do guia**: no guia em grade (Configurações → EPG → Visualização → Guia em grade), segure OK num programa futuro; na tela do canal (pela busca), selecione um programa de "A seguir". O 🔔 marca o lembrete. Um minuto antes do início aparece um aviso por cima de qualquer tela, inclusive do player, com "Assistir". Com o app fechado, sai uma notificação na hora certa (alarme exato; na TV a notificação fica no painel do sistema).
- **Premium revalidado no servidor**: ao abrir o app (e a cada 6 h com ele aberto) a chave é conferida no portal. Revogada, vencida ou desvinculada, o Premium fica suspenso; se a chave voltar a valer, ele volta sozinho, sem redigitar. Sem internet ou com o portal fora do ar, nada muda. Mudanças de plano chegam sem reativar. Requer o portal com `/api/license/v1/refresh`.

### Changed

- Falha ao atualizar o guia (EPG) agora fica registrada no log do aparelho, em vez de sumir em silêncio.
- **Nome "Tarta TV" em todos os textos** e nos 6 idiomas: nome embaixo do ícone, canal na tela inicial da TV, "Sobre", boas-vindas, saída e avisos (antes "TartaTV").

## [4.2.1] — 2026-12-21

### Changed

- **Aparência Clássica com a marca nova**: mantém as cores azul-marinho e turquesa, mas o logo passa a ser o "TV" da identidade atual, em turquesa, com as mesmas animações das outras aparências. A marca antiga (o "T" em gradiente) fica guardada no código como versão legada.
- **Nome escrito "Tarta TV"** em todas as aparências (abertura, carregamento e login), no lugar de "tarta tv".

### Fixed

- **Carregamento do filme com dois indicadores**: por trás do carregamento com a marca aparecia também o indicador pequeno padrão do player. Agora aparece um só, e o texto diz "Carregando…" (antes dizia "Conectando ao canal…" também em filmes e episódios).

## [4.2.0] — 2026-12-21

### Added

- **Sincronização entre aparelhos (Premium, #48)**: Configurações → Sincronização conecta o aparelho à conta do site por QR code (confirmado no celular) ou com e-mail e senha. Favoritos, "Quero ver" e o progresso de filmes, episódios e séries ficam iguais em todos os aparelhos com Premium, em até um minuto; sem internet, as mudanças esperam e vão depois. Os perfis se combinam pela mesma lista e o mesmo nome. Cada aparelho precisa da própria chave Premium. Vale a alteração mais recente, mesmo em aparelho com o relógio errado. Na conta do site: aparelhos conectados, apagar os dados sincronizados e excluir a conta.
- **Modo leve para aparelhos fracos (#54)**: Configurações → Modo leve (Automático, Ligado, Desligado). No automático liga sozinho em aparelhos com pouca memória (menos de 2,5 GB ou marcados pelo Android como de pouca memória). Ligado: imagens mais leves e cache menor, sem texto rolando nos cartões, sem animação no menu lateral, OK no canal abre direto em tela cheia (sem a prévia, que abria um segundo player) e buffer do player menor. A troca vale na hora.
- **Aparências (#55)**: Configurações → Aparência, com miniatura de cada uma e troca na hora: **Nova** (padrão), **Clássica** (as cores e a marca de antes da 4.0.8) e, no Premium, **Alto contraste** e **Escuro neutro**. A marca, a abertura e o carregamento seguem a aparência; o ícone na tela inicial do aparelho não muda. Se o Premium acabar, volta para a Nova sem perder a escolha.
- **Áudio automático e escolha por canal (#56)**: cada canal, filme ou série abre na melhor faixa de áudio no mesmo idioma que a saída aceita (Atmos em passthrough > 7.1 > 5.1 > 2.1 > estéreo). A faixa escolhida no player fica guardada só para aquele canal, filme ou série (a série inteira) e por perfil, inclusive "decodificar no aparelho". Novo Configurações → Áudio: formato preferido (Automático, Estéreo, 5.1, 7.1/Atmos), passthrough e "Limpar escolhas de áudio por canal".

### Changed

- **Escolha de idioma do áudio** não vira mais o padrão de todos os canais: vale só para o canal, filme ou série em que foi feita (#56).

## [4.0.9] — 2026-12-21

### Added

- **Legendas externas (Premium, #45)**: em filmes e episódios, Opções → "Legenda externa" carrega um arquivo SRT ou VTT pelo seletor de arquivos, por endereço (URL) ou **enviado do celular**: a TV mostra um QR code e o arquivo vai direto pela rede de casa, sem passar pela internet. Ajuste de atraso de 0,5 em 0,5 s, na hora e sem recarregar o vídeo. A legenda e o atraso ficam guardados por filme ou episódio e por perfil. Acentos corretos também em arquivos Windows-1252. Usa o tamanho e o estilo de legenda das Configurações.

### Fixed

- **Tela "Seja Premium" fechava o app**: apertar ↑ no controle logo depois de ativar a chave derrubava o app (4.0.8).

## [4.0.8] — 2026-12-20

### Added

- **Comando de voz (Premium, #52)**: botão de microfone no player e na Busca para TV, celular e central multimídia. Entende "próximo canal", "canal 5", "abrir Globo", "categoria esportes", "pausar", "silenciar", "trocar legenda" e variações. Com mais de um canal parecido, pergunta qual. Novos links `tartatv://canal/…` e `tartatv://categoria/…`. Comandos, testes e limitações em `docs/VOZ.md`.
- A sessão de mídia informa canal, categoria e logo ao sistema e continua ativa no mini-player: ⏭/⏮ do fone ou do carro trocam de canal também ali.

### Changed

- **Nova identidade visual (#53)**: marca "TV" num traço só, amarelo sobre índigo, no ícone, banner da TV, abertura, carregamento, notificações e em todas as telas.
- A tela "Seja Premium" e a loja deixam de anunciar programas que já passaram, Multi-View e gravação.

### Fixed

- **Ativar a chave na tela "Seja Premium" pela TV**: o controle não alcançava o campo da chave. No celular, a lista de benefícios em Configurações não fica mais espremida.
- **Conteúdo adulto sem PIN**: a Busca, a busca global da TV e os links `tartatv://play` mostravam ou abriam canais e filmes adultos sem pedir o PIN. Agora ficam escondidos enquanto trancados, e os links pedem o PIN.
- O mini-player mostrava (e reabria) o canal anterior depois de trocar de canal em tela cheia.
- **Tecla de busca do controle com um diálogo aberto** (senha, Premium, faixas…): o diálogo sumia e não abria mais até reiniciar o app.
- Na abertura do app, um aparelho Premium podia ser tratado como gratuito por um instante.

## [4.0.7] — 2026-11-08

### Changed

- **Atualização automática pelo portal**: o app procura e baixa as versões novas em tv.muchila.com.br (o GitHub fica de reserva). Preparação para o repositório do código ficar particular sem cortar as atualizações das TVs e centrais.

### Fixed

- **Séries com temporadas vazias** (#51): tocar numa temporada que o provedor não devolveu episódios agora abre o aviso "Esta temporada não retornou episódios do servidor" — antes o botão não reagia e parecia travado. Em séries muito grandes (ex.: A Fazenda, ~1.600 episódios) alguns provedores só enviam as temporadas mais recentes; o app mostra todas as temporadas declaradas, mas não tem como exibir episódios que o servidor não manda.

## [4.0.6] — 2026-11-08

### Changed

- **Tamanho da interface vira benefício Premium**: no gratuito ficam o Automático (que já amplia a central multimídia) e 85%; 100% a 150% abrem a tela "Seja Premium". Vale para qualquer plano Premium, inclusive chaves já vendidas. Um tamanho escolhido antes no gratuito volta para o Automático.

## [4.0.5] — 2026-11-07

### Added

- **Tamanho da interface** (Configurações → Exibição): Automático, 85%, 100%, 115%, 130% ou 150% — aumenta ou diminui textos, botões e cards em qualquer aparelho. No automático a **central multimídia já abre 35% maior** (telas de 1024×600/1280×720 em densidade baixa deixavam tudo miúdo); TV e celular seguem como antes.

### Fixed

- Diálogos e listas de opções (pop-ups) acompanham a escala da interface — na TV com densidade normalizada eles abriam no tamanho original do aparelho.
- "Enviar log" em Android 6 e 7: a leitura do log do sistema usava uma chamada só disponível a partir do Android 8.

## [4.0.4] — 2026-11-07

### Fixed

- **Central multimídia**: engatar a ré (câmera de ré abrindo por cima do app) não pausa mais o canal, filme ou série — o áudio continua, como no Spotify, e o vídeo volta sozinho quando a câmera fecha. Vale também para GPS ou outra tela do sistema por cima do player. Na TV, celular e tablet nada muda.

### Added

- **Enviar log** (Configurações → Sobre): manda ao suporte o diário do app — tela entrando/saindo, motivo de cada pausa do player (foco de áudio, saída desconectada…), erros e falhas — com usuário, senha e servidor da lista removidos. A tela mostra um código curto para informar ao suporte.

## [4.0.3] — 2026-10-26

### Fixed

- **Boas-vindas**: o botão "Concordo e quero continuar" já aparecia azul ao abrir, parecendo selecionado antes de o foco chegar nele. Agora o azul indica só o foco; o botão principal se destaca pelo texto em negrito.
- Primeira versão publicada com a **chave de assinatura permanente**: a partir da 4.0.2, as atualizações instalam por cima pela própria atualização do app.

## [4.0.2] — 2026-10-26

### Added

- **Benefícios do Premium** (#35): além de tirar os anúncios, o Premium libera perfis/listas ilimitados (gratuito: 2) e o player web sem anúncios com a mesma chave; Multi-View, gravação, catch-up pela EPG, legendas externas e sincronização aparecem como "em breve". Os benefícios vêm do plano dentro da chave assinada (`f`); chaves antigas valem como Premium completo. Tela "Seja Premium" com QR code da loja (já com o ID do aparelho) ao tocar num recurso com cadeado; Configurações → Premium lista o que o plano inclui.
- **Anúncios da casa** (#34): sem anunciante configurado, a versão gratuita mostra um banner e um cartão de 5 s (pulável) promovendo o Premium, com QR code. Desligável no painel.
- **Formato de áudio no player** (#41): Opções → Formato de áudio — Automático, cada codec presente no conteúdo (Dolby Atmos, Dolby Digital, DTS…) ou PCM decodificado no aparelho; troca na hora, sem reiniciar o vídeo.
- **Tutorial na Início vazia** (#33): "Tudo pronto! Assista seu primeiro canal ou filme", atalhos (foco no Ao Vivo) e dicas do controle, no lugar do esqueleto de carregamento que ficava para sempre.
- **Logo animado** no menu superior (#37) e nas telas de boas-vindas e login (#42).

### Changed

- **Primeiro carregamento rápido** (#32): libera o app depois das categorias e dos canais ao vivo (antes esperava o catálogo inteiro — ~3 min na TV); filmes e séries carregam em segundo plano com um selo de progresso no topo; a tela de carregamento mostra a fase e uma barra de progresso. O login não dispara mais um download completo paralelo.
- **Configurações reorganizadas** (#39): na TV/tablet, menu lateral compacto por seção e só a seção escolhida à direita; campos com largura confortável. ← no conteúdo volta para a seção atual.
- **Painel de opções do player** em duas colunas compactas, sem rolagem (#40).

### Fixed

- **Standby em picture-in-picture** (#38): a tela fica ligada enquanto o vídeo toca, inclusive no PiP e no miniplayer (wake lock de tela; em TVs TCL a flag da janela era ignorada). Sair do player não desliga mais o "manter tela ligada" do app inteiro.
- **Foco no player**: o primeiro ↑ às vezes não levava o foco à barra superior e o → seguinte avançava o vídeo em vez de ir para Opções.

## [4.0.1] — 2026-10-26

### Added

- **DTS e Dolby TrueHD sem receiver** (#18): decoder FFmpeg só de áudio, compilado sem GPL (licença LGPL 2.1+), entra quando o aparelho não tem decoder nem receiver para o formato — DTS/DTS-HD, TrueHD/MLP e AC-3/E-AC-3 tocam em PCM em vez de ficar mudos. O passthrough para o receiver continua tendo prioridade. Reproduzível por `scripts/ffmpeg-lgpl` (Docker); fontes e licença em `app/libs/media3-decoder-ffmpeg-NOTICE.txt`.
- **Premium e anúncios ligados**: o app passa a usar o portal tv.muchila.com.br como servidor de licenças e de configuração de anúncios.

## [4.0.0] — 2026-10-25

### Added

- **Nova identidade visual** (#30): marca "T" em gradiente turquesa → violeta dentro de um anel luminoso animado, com "Tarta TV" — na splash, no carregamento do catálogo, na conexão do player e no menu superior. Novo ícone (com versão adaptativa para Android 8+), banner da Android TV e splash do sistema, gerados por `branding/generate-assets.py`.
- **Premium por chave de ativação vinculada ao aparelho** (#29): Configurações → Premium mostra o ID do aparelho no formato MAC e aceita a chave de 16 caracteres. Uma chave vale para um único aparelho ("Licença já vinculada a outro dispositivo" nos demais); a licença é um token assinado (ECDSA) validado offline a cada abertura, guardado em armazenamento criptografado — editar os arquivos do app invalida a licença. Servidor de referência em `server/license-worker` (Cloudflare Worker + D1).
- **Versão gratuita com anúncios** (#29): banners discretos e não focáveis na Início e no detalhe do filme, vídeo antes (pre-roll) e depois (post-roll) do conteúdo por tags VAST de qualquer ad server, com tempo limite (o conteúdo abre mesmo se o anúncio falhar), intervalo mínimo entre anúncios e botão "Pular". Ativar o Premium desliga tudo na hora. Desligado enquanto o build não tiver servidor configurado.
- **Dolby Atmos / DTS** (#18): passthrough em bitstream para receiver/soundbar (E-AC-3 JOC, TrueHD, AC-3, E-AC-3, DTS, DTS-HD, DTS:X) com opção de forçar PCM; selo "Dolby Atmos · 7.1 · Passthrough" ao lado do título; codec no seletor de áudio; e, quando nenhuma faixa de áudio toca no aparelho, aviso com atalho para o player externo em vez de vídeo mudo.
- **Central multimídia** (#23): tipo de aparelho "Central multimídia (carro)"; ducking com instruções do GPS e pausa em chamadas (foco de áudio); botões ⏭/⏮ do volante trocam de canal (MediaSession); knob rotativo navega como D-pad; opção "Só áudio com o veículo em movimento" (velocidade do GPS).
- **Celular e tablet** (#22): gestos no player (brilho à esquerda, volume à direita, toque duplo ±10 s, toque alterna controles), paisagem automática no celular e Picture-in-Picture automático no Android 12+.
- **Arquitetura multi-dispositivo** (#20): detecção de classe de aparelho (TV, celular, tablet, carro) e mapeamento unificado de entrada (D-pad, teclas de mídia, CH+/CH−, knob). Ver `docs/MULTI_DISPOSITIVO.md`.
- **Gaveta lateral retrátil na TV** (#21): em Ao Vivo, Filmes, Séries e Favoritos a gaveta de categorias abre quando recebe o foco e recolhe num trilho com o nome da categoria quando o foco vai para a grade.
- **Conteúdo adulto em Assistidos recentemente** (#26): nova opção no Controle parental (desligada por padrão; ligar pede o PIN). O filtro é aplicado na consulta, então alternar mostra/esconde na hora. A tela inicial da Android TV nunca mostra adulto.
- **Auditoria de features e backlog** (#19): `docs/AUDITORIA_4.0.md`.

### Fixed

- **Layout cortado em TVs de 32"–100"** (#17): margem de segurança contra overscan (padrão 5%, ajustável em Configurações → Tela) e densidade normalizada — a interface ocupa a mesma proporção da tela em qualquer TV/TV box, seja qual for a resolução ou o DPI que o aparelho informa.
- **Atualização automática não aparecia** (#28): a checagem e o download rodavam na thread principal e falhavam em silêncio; a comparação usava o número de commits contra um código derivado da tag. Agora compara as versões (SemVer), o diálogo aparece ao abrir o app com o botão focado, "Verificar atualização agora" abre o mesmo diálogo (antes só notificava — e notificação não aparece na Android TV), o download é atômico e há fallback de instalador para TV boxes.
- **Travamento ao segurar ↑/↓ nas listas** (#25): teclas de seta que chegam rápido demais são descartadas (~11 movimentos/s), as listas deixaram de fazer buscas O(n) por item durante a rolagem e o carregamento de logos ganhou limite de paralelismo e cache.
- **Foco perdido ao voltar das categorias para os canais** (#27): o foco volta ao último canal focado; após trocar de categoria, vai para o primeiro canal visível. Da grade, ← na primeira coluna leva à categoria selecionada.
- **Favoritos** (#24): miniplayer de prévia como no Ao Vivo (OK abre a prévia, OK de novo a tela cheia) e zapping restrito aos favoritos quando o canal foi aberto por lá.

### Changed

- **Termos de Uso e Política de Privacidade** atualizados (anúncios na versão gratuita, licença Premium, localização no modo carro, checagem de atualização) — o app pede novo aceite.

## [3.1.0] — 2026-09-23

### Fixed

- **App travado ao religar a TV** (#6): com um canal aberto, desligar a TV só pausava o player; ao religar, a tela voltava congelada no último quadro e, ao voltar ao menu, a grade podia aparecer vazia e sem foco. Agora o Ao Vivo solta a conexão quando o app sai de primeiro plano e é ressintonizado na borda ao vivo ao voltar; filme/episódio salva a posição e retoma de onde parou. A categoria restaurada recarrega os itens e o foco inicial da gaveta de categorias é refeito quando as categorias chegam.
- **Relógio de hora em hora não aparecia** (#7): o chip vivia só na Home (sumia no player) e o agendamento usava o relógio de uptime, que para durante o standby da TV. Agora fica na raiz do app — aparece também sobre o player —, checa o relógio de parede e fica 10s na tela, maior. Continua opt-in em Configurações.
- **Reconexão do canal parecia travada** (#8): 10 tentativas (eram 3) com intervalo crescente de 1s/2s/3s, sempre voltando à borda ao vivo, e um vigia que reconecta quando o canal fica 20s carregando sem receber nenhum dado. O overlay mostra "tentativa N/10".
- **Canais demorando para abrir** (#9): o player passa a usar OkHttp com o mesmo User-Agent da API e redirects http↔https (antes mandava o UA "Dalvik" e não seguia redirect entre protocolos), começa a tocar com 1s de buffer (era 2,5s) e a prévia é derrubada antes de abrir o canal em tela cheia — contas Xtream com limite de 1 conexão faziam o player esperar o servidor liberar a conexão da prévia.
- **Canais fora de ordem** (#11): ordenar por ID usa só o número do canal — os sem número vão para o fim, em ordem alfabética, em vez de caírem no ID interno no meio da numeração; o refresh por categoria substitui a categoria inteira (não deixa mais canais antigos com a numeração velha); e o zapping ←/→ no player segue a ordem da lista.
- **Sem ponteiro no player em tela cheia** (#12): ↑/↓ mostram os controles e focam Voltar; ←/→ passam por Voltar, Opções e Próximo; ↓ devolve o foco ao vídeo.
- **TV lenta depois de vários liga/desliga** (#16): as prévias continuavam baixando e decodificando com a TV desligada; o catálogo inteiro era baixado de novo a cada volta do player, em paralelo com o refresh em segundo plano; e o buffer do player podia passar de 100 MB de memória. Agora as prévias param em segundo plano, roda um refresh completo por vez (por categoria, com pico de memória de uma categoria) e o buffer tem teto de 32 MB (8 MB nas prévias).

### Added

- **Seletor de áudio e legenda** (#15): linhas "Áudio" e "Legenda" no painel de opções do player (engrenagem). Os idiomas aparecem pelo nome ("Inglês", "Español"…), a faixa em uso fica destacada e o idioma escolhido é lembrado no próximo episódio/canal.
- **Cronômetro de carregamento** (#10): mm:ss nos overlays "Conectando" e "Reconectando", do pedido do canal até o primeiro quadro — também no zapping, junto com o nome do canal.

### Changed

- **Favoritos no padrão das demais telas** (#13): gaveta com Canais, Filmes e Séries (com contagem) e grade de cards de 95dp com busca, como Filmes/Séries/Ao Vivo; no celular, chips + grade. Série favorita agora abre a série (antes o clique não fazia nada) e segurar OK remove dos favoritos. Saiu o painel de prévia, que abria stream só de passar o foco.
- **Fontes** (#14): escala mais compacta — títulos e corpo menores para aproveitar a tela —, menu superior mantido em 12sp e a menor fonte do app (11sp) reservada a sinopse e descrição.
- **Ao Vivo abre na ordem numérica do provedor** por padrão. Quem já escolheu outra ordenação mantém a escolha.

## [3.0.0] — 2026-07-28

### Added

- **Guia de programação em grade (estilo TV)** — novo 4º modo de visualização do Ao Vivo, escolhível em Config → EPG → Visualização ("Guia em grade"). Canais nas linhas × horário nas colunas, com os programas da EPG posicionados por horário, régua de horas no topo e uma linha vermelha marcando o "agora". A coluna de canais fica fixa à esquerda enquanto a linha do tempo e a régua rolam juntas (scroll horizontal compartilhado, sempre alinhadas). Navegação por D-pad: ←→ entre programas na mesma faixa, ↑↓ entre canais, e o seletor de categoria no topo troca a grade inteira. Cada célula de canal e cada bloco de programa é focável — OK/clique abre o canal —, então a grade continua navegável mesmo em categorias sem EPG (ex.: canais 24h), onde a faixa mostra "Programação não disponível". Reaproveita a EPG (XMLTV do provedor ou URL externa) que o app já baixava; nova query de range no `EpgDao` monta a janela de 8h a partir da hora cheia atual.

## [2.3.1] — 2026-07-28

### Fixed

- **Controle remoto travava na Busca depois de digitar**: ao fechar o teclado pelo próprio botão ✓/Done (em vez do Voltar), o campo continuava internamente em modo de edição com o teclado escondido — o foco ficava preso num campo invisível e o D-pad parava de responder na tela inteira. O usuário digitava a busca, via os resultados, mas não conseguia navegar até eles nem sair da tela sem forçar o fechamento do app. Agora o Done sai da edição e o foco volta pro campo, liberando a navegação até os resultados. O mesmo reforço de foco foi aplicado aos campos de texto compartilhados (Login, Perfis, Configurações, filtros de Filmes/Séries), que tinham o mesmo risco latente.
- **Textos fixos em português apareciam mesmo em outros idiomas** (bug de tradução): "Canal N" (card e detalhe do canal), os rótulos "Ao vivo/Filme/Episódio" do mini player, o título "Episódios — T{n}" e o nome de episódio sem título ("Episódio N") estavam escritos direto no código, ignorando o idioma escolhido. Todos viraram recursos traduzidos (pt, en, es, fr, it, de).

### Changed

- **Detalhe do canal alinhado às telas de detalhe de filme/série**: título em `titleLarge` (era `headlineMedium`), pôster responsivo ao tipo de dispositivo (era fixo em 180dp) e botões compactos — mesma linguagem visual de Filme/Série.

## [2.3.0] — 2026-07-28

### Changed

- **Tela de login redesenhada**: era a única tela do app que ainda usava os campos e o botão padrão do Material3 em vez do padrão visual (campo em pílula, rótulo acima, `TouchableButton`) já usado em Perfis, Configurações e no PIN parental — a primeira tela que um usuário novo vê destoava do resto do app. Agora usa os mesmos componentes, com o mesmo comportamento seguro para D-pad (foco não abre o teclado sozinho).
- **Estados de carregamento consistentes**: Filmes, Séries e Ao Vivo mostravam um texto "Carregando…" sem estilo em alguns pontos (categoria inicial na TV, grade de itens no telefone) enquanto outras partes do app já usavam o indicador com spinner (`InlineLoading`). Unificado em todas as 9 ocorrências dessas 3 telas.

## [2.2.1] — 2026-07-28

### Fixed

- **Painéis de resultado da Busca cortavam a seção "Séries" fora da tela**: os cards de Canais/Filmes/Séries usavam 110dp de largura (aspecto 2:3 nos pôsteres) — a soma das 3 linhas passava da altura útil da TV e a 3ª linha ficava fora da primeira dobra. Reduzido para 84dp (mesma largura usada em "Continuar" na Início), enxugados os espaçamentos entre seções e reduzido o padding geral da tela — ainda sobrava scroll residual mesmo com os cards menores.
- **Teclado numérico do PIN parental**: em Android TV, o campo de senha abria o teclado numérico do sistema como um painel flutuante numa posição fixa da tela, desconectado do diálogo — o print que o usuário mandou mostrava o diálogo "Conteúdo restrito" num canto e o teclado solto em outro, sem relação visual entre os dois. Trocado por um teclado numérico (0-9 + apagar) desenhado dentro do próprio diálogo, navegável por D-pad, com confirmação automática assim que o PIN atinge o tamanho salvo — sem depender mais do IME do sistema.

### Changed

- **Campo de busca e chips de filtro (Tudo/Canais/Filmes/Séries) agora dividem uma linha só**: antes ocupavam duas linhas empilhadas — o campo sozinho numa linha inteira e os chips embaixo. Ganha mais espaço pros painéis de resultado.
- **Botão "Limpar" (histórico de busca)**: virou um ícone compacto na ponta oposta ao título "Buscas recentes" em vez de um botão com texto colado nele, disputando atenção com o cabeçalho da seção.

## [2.2.0] — 2026-07-27

### Changed

- **Polimento visual em Filmes, Séries e Busca**: sem mudar densidade de grid nem fluxo de navegação — passada de acabamento em hierarquia, espaçamento e consistência entre telas.
  - Pôsteres (`PosterCard`) ganharam gradiente no rótulo do título em vez da faixa preta sólida, deixando a transição para o texto mais suave.
  - Cartões de categoria (`CategoryCard`, usado em Filmes/Séries/Ao Vivo no telefone) ganharam uma barra de destaque à esquerda e o contador de itens virou uma etiqueta arredondada, mesma linguagem visual do drawer de categorias.
  - Botão "Filtros" (Filmes/Séries) ganhou ícone, alinhado ao padrão já usado no botão de ordenação.
  - Cabeçalhos do drawer de categorias ("Categorias de filmes"/"Categorias de séries") ganharam um ícone.
  - `ErrorState` (usado em várias telas) ganhou um ícone de alerta ao lado da mensagem.
  - Busca: os botões da tela (chips de filtro, "Limpar" histórico, chips de histórico) tinham 3 tamanhos/fontes diferentes — agora todos usam o mesmo padrão compacto. Chips de filtro perderam o prefixo "•" redundante (a cor já indica seleção) e os chips de histórico ganharam um ícone de relógio.

## [2.1.1] — 2026-07-27

### Fixed

- **Favoritos e Lista voltaram a formato de lista vertical**: os cards em linha horizontal da 2.1.0 usavam o tamanho padrão de `PosterCard`/`ChannelCard` (220–320dp) — só cabiam 1-2 por linha, escondendo a maior parte da coleção atrás de scroll lateral (ex.: só 5 de 30 canais visíveis por vez). Voltou pro formato de lista compacta em 3 colunas (canais|filmes|séries), que mostra muito mais itens simultaneamente (9+ por coluna). Removido também o título de página redundante ("Favoritos"/"Lista" já aparecem selecionados no menu principal), abrindo mais espaço útil.

## [2.1.0] — 2026-07-27

### Changed

- **Menu principal com ícones, sem cortar mais nenhuma aba**: cada aba (Início, Buscar, Ao Vivo, Filmes, Séries, Favoritos, Lista, Config) ganhou um ícone ao lado do rótulo, em TV e em telefone. Em TV os ícones ficaram pequenos de propósito (14dp) — grandes demais desequilibrava a barra — e o espaçamento/padding de cada aba foi reduzido até as 8 caberem numa linha só em 1080p, sem precisar da barra rolar horizontalmente pra alcançar "Config".
- **Favoritos e Lista redesenhados**: as 3 colunas estreitas de linhas minúsculas (thumb 36dp + texto) deram lugar a seções empilhadas em linhas horizontais de cards grandes — mesmo padrão visual usado em Filmes/Séries/Ao Vivo (`PosterCard`/`ChannelCard`). Favoritos mantém o painel de preview lateral em TV/Tablet, atualizado pelo item em foco; telefone (que antes não tinha tratamento próprio nessas duas telas) agora empilha as seções em largura cheia, sem o preview.
- **Início sem scroll vertical**: as 3 seções (canais recentes, continuar séries, continuar filmes) preenchidas ao mesmo tempo faziam a 3ª ficar cortada na borda inferior em TV 1080p, forçando scroll — pôsteres reduzidos de 96dp para 84dp pra caber as 3 na primeira dobra.

## [2.0.0] — 2026-07-27

### Added

- **Auto-update em app**: worker periódico (12h) checa a última release no GitHub, baixa o APK em segundo plano e notifica — só falta o toque de confirmação do instalador do sistema (Android não permite pular essa etapa sem privilégio de sistema). O diálogo de atualização em primeiro plano ganhou o mesmo fluxo com barra de progresso, e Config → Sobre tem um botão "Verificar atualização agora" pra forçar a checagem numa TV específica.
- **3 visualizações no Ao Vivo** (Config/botão na tela): grade com PIP (original), lista com coluna de categorias + preview, e lista com preview ocupando o resto da tela (sem coluna de categorias — Voltar abre um seletor de categoria em tela cheia). Em todos os modos, o preview só começa a tocar quando o usuário confirma o canal com OK/Enter — mover o foco com o D-pad não dispara stream nenhum; confirmar de novo o canal já em preview abre em tela cheia.
- **Player externo (MX Player / VLC…)**: opção "Abrir em player externo" no painel de opções do player e seleção do app preferido em Config → Player avançado. Faz handoff do stream atual via `ACTION_VIEW` (com fallback pro seletor do sistema). Saída prática pro erro de HEVC/4K não suportado pelo decoder interno.
- **Painel de opções do player** (engrenagem na overlay): proporção da tela (Ajustar/Zoom/Preencher), velocidade (0.5×–2×), sleep timer (15/30/60/90 min), áudio-only, estilo/tamanho de legenda e formato do canal — tudo navegável por D-pad.
- **Seleção de decoder** (Config → Player avançado): Automático / Forçar hardware / Forçar software, via `MediaCodecSelector` na `RenderersFactory`. Forçar software resolve a maioria dos casos de "formato não suportado".
- **Formato do stream HLS ↔ TS**: padrão global em Config + override por canal direto no player (salvo por canal e reaplicado).
- **Customização de legenda**: tamanho (75–200%) e presets de estilo (padrão/contorno/fundo preto/amarelo) aplicados ao `SubtitleView`.
- **Modo rádio / áudio-only**: desliga o renderer de vídeo (economiza banda/CPU) e mostra a marca + título no lugar da tela preta.
- **EPG externa + correção de fuso**: URL XMLTV própria e offset em minutos (Config → EPG), aplicados no `EpgRepository`.
- **Integração Android TV**: canal de recomendações na tela inicial do launcher (canais recentes + filmes em andamento) com deep links `tartatv://play?…` que abrem direto no player, e sugestões na busca global do sistema via `SearchSuggestionsProvider`.

### Changed

- **Tela de Configurações reorganizada**: as configurações viviam num fluxo contínuo de títulos soltos, sem separação visual — agora cada tema (Servidor, Controle parental, Geral, Sessão, Catálogo, Player avançado, EPG, Histórico, Sobre) fica num card próprio. A opção de visualização do Ao Vivo saiu do botão na própria tela e passou a morar em Config → EPG, junto do formato do canal.

### Fixed

- **Vídeo pausando sozinho em alguns canais Ao Vivo**: streams de alguns provedores emitem `STATE_ENDED` sem `#EXT-X-ENDLIST` (hiccup do encoder ou atraso no refresh do manifesto), e como Ao Vivo não tem "próximo item" na playlist, o player simplesmente ficava congelado sem nenhum erro disparado. Agora reconecta automaticamente (até 3 tentativas, mesmo fluxo do tratamento de erro existente) antes de mostrar uma mensagem definitiva.
- **Tela preta ao reabrir o app depois de desligar/religar a TV**: o publicador do canal de recomendações da Android TV (`HomeChannelPublisher`) fazia chamadas síncronas de `ContentResolver` direto na thread principal durante `onCreate`, antes do primeiro frame. Se o processo foi recriado do zero (comum após TV ficar muito tempo desligada) e o launcher/TvProvider do sistema ainda estivesse acordando do standby, a UI thread travava esperando essa chamada — sem ANR, sem input pendente pro watchdog cronometrar, só resolvia forçando parada do app. Agora roda em `Dispatchers.IO`.
- **Teclado do PIN de conteúdo protegido**: o diálogo de PIN parental usava `OutlinedTextField` cru do Material3, o único lugar do app que ainda não seguia o padrão "OK pra editar, Voltar pra sair" já usado no resto da UI pra D-pad de TV — o teclado virtual abria/fechava sozinho ao passar o foco por cima do campo, e Voltar fechava o diálogo inteiro em vez de só sair da edição. Trocado pelo `TvSafeTextField` já usado em Login/Perfis/Configurações.

## [1.3.2] — 2026-06-07

### Added

- **Zapping por D-pad no player Ao Vivo**: com um canal aberto, esquerda/direita do controle troca para o canal anterior/seguinte dentro da categoria (mesma ordem do drawer, com wrap-around nas pontas). O `PlayerViewModel` carrega os canais irmãos via `LiveCacheDao.getByCategory()` e o `zapLive(±1)` recompõe a reprodução sem voltar pra lista. Seek por D-pad (±10s) continua valendo para filmes/séries; timeshift (`tv_archive`) fica fora do zapping.

### Changed

- **Sessão do PIN parental dura 1 hora e sobrevive à navegação**: o desbloqueio era guardado num `remember` recriado a cada tela, então trocar de canal/categoria pedia a senha de novo; agora o timestamp é estático (escopo de processo) e a janela subiu de 15min para 1h. Digitou uma vez, vale 1h desde a última vez; reiniciar o app sempre tranca.

### Fixed

- **Conteúdo adulto/protegido fora dos históricos**: canais, filmes e séries em categorias adultas não entram mais em "Canais recentes" nem em "Continuar assistindo". Filtra em duas camadas — não grava no histórico ao reproduzir (`PlayerScreen`) e também esconde na leitura (`ContinueWatchingViewModel`), removendo entradas adultas gravadas antes do filtro existir. A marca de "adulto" usa a mesma regra das categorias (regex de nome + categorias marcadas manualmente).
- **Testes desatualizados voltaram a passar**: `MigrationCoverageTest` esperava o range de migrações até a versão 9, mas o schema já estava em 10 (com `MIGRATION_9_10` registrada) — agora alinhado. `XtreamDtoParsingTest` esperava `durationSecs` como `Int`, mas o campo virou `@Loose String?` na 1.3.0 — asserção corrigida para a string.

## [1.3.1] — 2026-05-20

### Fixed

- **Tela de detalhe de filme/série quebrava** com `No JsonAdapter for class String annotated [@Loose()]` para `durationSecs`/`rating`/`releaseDate`: na 1.3.0 esses campos viraram `@Loose String?` para tolerar tipos heterogêneos dos provedores, mas o `LooseStringAdapter` estava registrado apenas no Moshi local de `normalizedEpisodes()`. O Moshi global injetado por `AppModule` (usado pelo `MoshiConverterFactory` do Retrofit) agora também tem o adapter, então `get_vod_info` e `get_series_info` parseiam corretamente.

## [1.3.0] — 2026-05-19

### Added

- **Contagem por categoria**: Filmes, Séries e Ao Vivo mostram `Nome (N)` em cada categoria do drawer — número reativo via `observeCountByCategory()` nos DAOs, atualiza sozinho enquanto o Worker popula o cache.
- **PIN parental requer PIN atual** ao trocar: enquanto há PIN configurado, a tela de Config exibe um campo "PIN atual" extra; alteração só é aceita se bater com o salvo.
- **Nota (rating) nos pôsteres** de filmes e séries: chip "★ X.X" no canto superior esquerdo, escondido quando o provedor não retorna nota válida (0.0 = desconhecido).
- **Autoplay de episódios**: ao terminar um episódio, o próximo da série inicia automaticamente. A fila já carregava todos os episódios — agora `playWhenReady` é forçado em cada transição (caso o usuário tenha pausado o anterior).
- **Painel lateral de EPG** nas listas de canais ao vivo (TV/Tablet): a lista virou coluna única; ao mover o foco, o painel direito mostra programa atual + próximos do canal focado. OK arma o canal (indicador ▶), OK de novo abre o player.
- **Combo box D-pad friendly** (`ComboBox` + `ComboColumn`): botão que abre diálogo com lista de opções, usado em Config para Intervalo de atualização e Idioma do aplicativo (substituem linhas de botões que estouravam a largura da tela).
- **`TvSafeTextField`** reutilizável: campo de texto que não abre o IME apenas porque recebeu foco pelo D-pad. OK entra em edição (teclado aparece), Voltar sai. Adotado em login e editor de perfis.
- Botão **Favoritar** na tela de detalhe de séries (antes só existia o botão Lista, o que confundia o usuário a achar que estava favoritando).
- Snackbars de confirmação ao trocar Intervalo de atualização e Idioma em Config.

### Changed

- **Categorias** (Live/Filmes/Séries): grade passou para 4 colunas em TV e cards mais compactos; categorias agora vêm ordenadas alfabeticamente com as marcadas como adultas no final.
- **Filmes/Séries/Favoritos/Lista**: grids passaram a usar `GridCells.Adaptive` com pôsteres `fillWidth=true`, mantendo proporção 2:3. Em telas que reportavam tamanho de tablet, os pôsteres ficavam gigantes (2 por linha); agora se adaptam à largura disponível.
- **Filtro inline nas listas dentro de categoria**: na TV/Tablet, o filtro fica na mesma linha do título e da ordenação, à direita.
- **Filtro das listas** (`LocalFilterField`): foco do D-pad não abre mais o IME; só ao apertar OK. Voltar/Escape sai do modo edição mantendo o foco.
- **Player**: tecla Back é interceptada antes do PlayerView para sair de primeira (antes ela primeiro fechava o controller e exigia um segundo Back). Auto-hide forçado de 5s mesmo com player pausado/buffering. Título do canal/filme some 5s após a abertura.
- **Player na TV/Tablet**: voltar libera o playback ao invés de minimizar — o mini-player não é alcançável com D-pad. Em phone segue como antes.
- **OK do controle no player** respeita o foco: se um botão da overlay (Voltar/Faixas) está focado, OK aciona o botão; senão, alterna play/pause.
- **Tela de detalhe de filme/série**: foco inicial vai para o botão Assistir/Continuar. Sinopse virou focável + `BringIntoViewRequester` para o D-pad rolar até ela.
- **Tela de detalhe de série**: usa o botão Voltar do top bar (`RegisterHeaderBack`) em vez do botão inline. Mostra poster + metadados ao lado do título, igual ao detalhe de filme.
- **Config** virou layout de 2 colunas em TV/Tablet (Servidor/Parental/Catálogo à esquerda; Notificações/Idioma/Sobre/Sessão à direita) para reduzir scroll.
- **Modo Kids** agora oculta categorias marcadas como adultas mesmo quando o adulto não configurou um allowlist explícito (antes Kids sem allowlist era um no-op).
- **Tela de login**: rola e empurra o conteúdo com `imePadding` + `BringIntoViewRequester` — antes o teclado virtual cobria os campos.

### Fixed

- **Idioma do app não trocava em Android 12**: `AppCompatDelegate.setApplicationLocales` só aplica em runtime quando a Activity é `AppCompatActivity`; nossa `MainActivity` é `ComponentActivity`. Agora `IptvApp` e `MainActivity` sobrescrevem `attachBaseContext` lendo o tag de `SharedPreferences` e criando um `Context` com `Configuration.setLocale(...)` via `createConfigurationContext`. Strings de `values-en/`, `values-es/`, `values-it/`, `values-fr/`, `values-de/` agora pegam de verdade.
- **The Boys T3/T4 vazias** (e qualquer série com campos numéricos malformados): `EpisodeInfo.rating` / `durationSecs` / `releaseDate` vinham como `String`, `Int`, `Double` ou string vazia dependendo do episódio. Sem `@Loose`, Moshi falhava o parse de uma temporada inteira ao encontrar `"rating": ""`. Tipos agora são `@Loose String?` e convertidos em `toModel()`.
- **Continuar séries** ia para a tela de detalhe mesmo quando o último episódio já tinha sido concluído. Agora calcula e abre o próximo episódio.
- **Tela preta ao trocar de temporada** no detalhe de série + áudio do preview ao vivo vazando para o player principal.
- **Botão Atualizar catálogo** ficava silencioso: agora exibe snackbar "Atualizando catálogo." ao acionar, barra de progresso por fase enquanto o Worker roda, e snackbar "Catálogo atualizado." ao terminar.
- **Spinner fantasma** sobre o grid de categorias em TV: `PullToRefreshBox` ignorava o flag `enabled`, então refresh em background acionava o indicador mesmo em plataforma sem gesto de pull.
- **Episódios de séries** caindo em temporadas vazias: alguns provedores Xtream enviam todos os episódios sob a chave `"0"` mas trazem o número da temporada no campo `season` de cada episódio. Agrupamento agora usa o `seasonNumber` do episódio.
- **Episódios sem título/sinopse/poster**: `EpisodeInfo` aceita as variantes mais comuns dos provedores (`name`/`title`/`overview`/`cover_big`/`cover`/`image`).
- **Standby da TV durante playback**: `ExoPlayer.setWakeMode(WAKE_MODE_NETWORK)` + `FLAG_KEEP_SCREEN_ON` na janela do player mantêm CPU/tela acordadas enquanto está tocando.
- **`SQLITE_CONSTRAINT` (code 19) em Filmes Marvel/DC**: `INSERT OR REPLACE` não funciona em tabelas FTS5 — DAOs agora fazem `DELETE` + `INSERT` na transação.

### Changed

- **Config (Configurações)**: título do topo removido (o menu já indica onde o usuário está); seção Catálogo movida para a coluna direita, abaixo de Tipo de dispositivo; "Atualizar agora" e "Resetar progresso" lado a lado.
- **Combos e botões** da Config em modo compacto: `ComboBox` agora usa `TouchableButton(compact = true)` com texto `labelMedium`; `ComboColumn` com label `bodySmall` e spacing de 2dp; campos de texto ocupam largura total; toda a tela cabe sem scroll em TV/Tablet.
- **TabRow**: pílula da aba ativa agora destacada em azul; ao entrar em uma categoria, a primeira subcategoria é auto-selecionada.

## [1.0.0] — 2026-05-11

### Added

- **Material3 puro** começou: `EmptyState` e `ErrorState` migrados de `androidx.tv.material3` para `androidx.compose.material3` puro. Wrapper `IptvText`/`IptvIcon` em `ui/common/IptvText.kt` deixa o caminho aberto pros próximos arquivos — basta trocar a linha de import. Tabs/cards focáveis pelo D-pad permanecem em `tv.material3` (D-pad é o motivo de existir).
- **Plano de modularização**: `MODULARIZATION.md` documenta o split alvo (`:app` / `:ui` / `:data` / `:domain` / `:core`), ordem de migração, e o que já está pronto pra mudar como `M3uParser` / `parseYear` (zero deps Android).
- **Skeleton Stalker (Ministra) Portal**: `StalkerClient` faz handshake nos endpoints comuns (`portal.php` e `stalker_portal/server/load.php`) com header `Cookie: mac=...`. Não integrado ao pipeline de catálogo ainda — base para o trabalho de continuidade.
- **SyncBackend ponto de extensão**: interface `SyncBackend` com push/pull para favoritos, watchlist e progresso, escopado por `profileId`. `NoopSyncBackend` é o binding padrão registrado no Hilt — comportamento atual (offline-only, zero telemetria) preservado. Adicionar uma impl real depois é só trocar o `@Provides`.
- **Suporte a M3U como provedor alternativo**: novo enum `ProviderType` no `Profile` (XTREAM / M3U); editor de perfil mostra rádio Xtream/M3U e troca o label do host + esconde usuário/senha quando M3U. `M3uParser` lê `#EXTM3U` com `tvg-id`, `tvg-logo` e `group-title`; `M3uRepository` faz fetch HTTP, popula `category_cache` (group-title vira categoria) e `live_cache` (URL bruta vai num novo campo `streamUrl`). `CatalogCacheRepository` despacha entre Xtream e M3U conforme o `provider` do perfil ativo; abas Filmes/Séries ficam vazias em perfis M3U. PlayerScreen usa `streamUrl` direto quando disponível. Migração Room 8→9 acrescenta a coluna. Cobertura: 3 testes para o parser.
- **Preparação F-Droid**: metadados Triple-T em `fastlane/metadata/android/{en-US,pt-BR}/` (title, short_description, full_description, changelogs/1.txt) e guia `FDROID.md` com checklist de submissão e manifesto sugerido para `fdroiddata`. Auditoria de dependências confirma ausência de SDKs proprietários (Firebase/GMS/Crashlytics/Sentry).
- **Testes Compose UI** rodando no `:app:testDebugUnitTest` (Robolectric, sem device/emulador): `EmptyStateTest` valida render do estado vazio, `AdvancedFiltersTest` valida parsing/aplicação dos campos do diálogo de filtros, `PortCandidatesTest` valida geração de candidatos no login. Setup: `TestApp` substitui `IptvApp` (que abre EncryptedSharedPreferences eagerly) via `robolectric.properties`; `ComponentActivity` registrada no manifest para hostear `runComposeUiTest`.
- **i18n it/fr/de**: traduções completas de `strings.xml` em italiano (`values-it`), francês (`values-fr`) e alemão (`values-de`) com paridade de chaves.
- **detekt** integrado via Gradle plugin (`./gradlew detekt`) com config minimalista em `config/detekt/detekt.yml` e build limpo. Limpeza inicial: imports não usados, lambda parameter shadowing, `IllegalStateException` → `check(...)` no fluxo de detecção de porta.
- **Teste de cobertura de migrações Room**: `MigrationCoverageTest` valida que `ALL_MIGRATIONS` cobre todo o range de versões do banco — bumpar `version` sem registrar a migração quebra o `:app:testDebugUnitTest` antes do release.
- **`network_security_config.xml` por domínio**: cleartext segue habilitado para o host Xtream do usuário (provedores comuns rodam em HTTP), mas endpoints próprios de update (`api.github.com`, `github.com`, `objects.githubusercontent.com`, `dl.google.com`) ficam bloqueados em cleartext — defesa em profundidade contra MITM/DNS spoofing.
- **Diagnóstico — exportação manual**: Config → Sobre → Diagnóstico ganhou botões **Copiar** (clipboard) e **Compartilhar** (intent ACTION_SEND). Continua estritamente opt-in: nada sai do dispositivo automaticamente, o usuário escolhe quando e para onde enviar o log.
- **Auto-update v2**: diálogo de nova versão agora mostra o changelog completo do release (área scrollable até 220dp), título "O que mudou nesta versão" e botão **Pular esta versão** que persiste a versão ignorada em DataStore — o app só notifica de novo quando outra versão for publicada.
- **Perfil Kids**: novo toggle no editor de perfil. Quando ativo, esconde as abas Busca, Lista e Config (criança não troca de perfil nem usa busca livre) e filtra Live/Filmes/Séries para mostrar só as categorias liberadas pelo responsável (campo `allowedCategories` no Profile, no formato `"kind:id"` para diferenciar canais/filmes/séries que compartilham nomes).
- **Recomendações no Home**: novas linhas "Porque você viu X" com filmes e séries similares ao último assistido (ou favoritado, ou ao melhor avaliado em primeiro acesso). Recomendações são 100% locais — `Recommender` calcula score por sobreposição de tokens (gênero, elenco, categoria, década, faixa de avaliação) sobre o cache do catálogo. Sem rede, sem telemetria.
- **Multi-perfil v2 — isolamento de dados**: favoritos, watchlist e progresso (filme/série/episódio) agora têm `profileId` no schema. Cada perfil enxerga só os próprios itens; trocar de perfil rebusca tudo automaticamente. Migração 7→8 do Room reescreve as tabelas com chaves compostas; rows existentes ficam atribuídas ao perfil sentinela `default` e seguem visíveis até o usuário ativar um perfil nomeado.
- **Mini-player persistente**: ao dar back na tela do player, em vez de fechar, o player encolhe para uma faixa fixa no rodapé das abas com play/pause, título e botão fechar. Tap reabre a tela cheia. Implementado via `ActivePlaybackHolder` activity-scoped que detém o ExoPlayer entre PlayerScreen e MiniPlayer; release real só quando o usuário fecha o mini ou a Activity é destruída.
- **Watchlist** ("Lista para assistir") separada de Favoritos: nova entidade Room `watchlist` (migração 6→7), `WatchlistDao`, nova aba dedicada entre Favoritos e Config, botão "Adicionar à lista" no detalhe de filmes e séries com snackbar de feedback. Item pode estar em Favoritos e Watchlist independentemente.
- **Filtros avançados** em Filmes e Séries: ano (intervalo de–até), avaliação mínima, e — em séries — multi-seleção de gêneros derivados do catálogo da categoria. Botão "Filtros" ao lado do "Ordenar"; indicador `•` quando há filtro ativo.
- Login com **detecção automática de porta**: quando o usuário informa só o domínio, o app testa em paralelo o host original + portas comuns de Xtream (8080, 8880, 80, 25461) e usa a primeira que autenticar. Botão mostra "Detectando porta…" enquanto sonda.
- **Histórico de busca** persistente: até 10 termos recentes (DataStore), apresentados como chips no estado pré-busca com botão "Limpar". Termos só são salvos quando produzem resultados.
- EPG no detalhe do canal agora usa **layout vertical de duas linhas no Phone** (horário em label, título em destaque, descrição compacta) — antes ficava apertado em uma linha só.
- Empty states ilustrados em Favoritos, Continuar Assistindo e Busca (estado vazio + estado pré-busca) com ícone, título e mensagem amigável.
- Snackbar host global (`LocalSnackbar`) e feedback em ações silenciosas: favoritar, salvar perfil, excluir perfil, trocar perfil, salvar credenciais, salvar PIN, atualizar catálogo.
- Pull-to-refresh nas categorias de Live/Filmes/Séries quando rodando no Phone (`PullToRefreshBox` baseado em `NestedScrollConnection`, sem dependência do Material3 1.3+).
- Perfis ordenados por último uso: o perfil ativo aparece primeiro, seguido pelos perfis usados mais recentemente. `Profile.lastUsedAt` é tocado em `activateProfile`.
- `.markdownlint.json` com regras pragmáticas para o repositório.
- Multi-perfil: vários servidores Xtream salvos com nome próprio e PIN parental opcional por perfil. Tela "Gerenciar perfis" no Settings.
- Notificações: 4 canais (catálogo, novos episódios em séries favoritas, lembrete "continuar assistindo", erros do servidor). Permissão `POST_NOTIFICATIONS` solicitada via Settings no Android 13+.
- `ResumeReminderWorker`: ping semanal quando há progresso dormente >3 dias.
- Espanhol (`values-es/`) com paridade total.
- Strings de acessibilidade (`a11y_*`) em pt/en/es; `Lock` overlay agora narrável pelo TalkBack.
- Botão de busca pelo notch: header do TartaTV no topo das tabs no Phone, sempre dentro da safe area.

### Changed

- **Toolchain bump conservador**: Kotlin 1.9.24 → 1.9.25, KSP correspondente, Compose Compiler 1.5.14 → 1.5.15, Compose BOM 2024.06 → 2024.09.03 (traz Material3 1.3+ disponível para uso futuro). AGP/Gradle mantidos para evitar quebras grandes. Build limpo, 16 testes passando, warning de `!!` redundante em `XmltvParser` corrigido de quebra.
- `androidx.tv.material3.Button` e `Card` substituídos por `TouchableButton` / `TouchableCard` em todas as telas: o toque agora funciona no celular, e o D-pad continua funcionando na TV.
- Tema agora `enableEdgeToEdge` + `safeDrawingPadding` por tela. Notch/Dynamic Island/gesture bar respeitados em Login/Onboarding/About/CrashLog/LegalViewer/CatalogLoading e nos overlays do Player.
- LoginScreen: removido host hardcoded, mensagens de erro 404/401/timeout amigáveis.
- Cards no Phone esticam `fillMaxWidth` com aspect ratio correto (sem dead space nas bordas).
- Player no Phone: `controllerHideOnTouch=true`, timeout menor, double-tap esquerda/direita para seek ±10s.
- Tabs no Phone com banner do TartaTV no topo da scroll bar.
- Back gesture do Android tratado em todas as telas detail (Movie/Channel/Series/About/CrashLog/LegalViewer) e nas seções (Movies/Live/Series ao sair de uma categoria).

### Fixed

- Botão "Sign in" não respondia ao toque no celular.
- HTTP 404 ao logar mostrava `HTTP 404` cru — agora explica que falta a porta no host.
- Conteúdo escondido pela câmera/notch nos celulares modernos.
- Categorias de filmes/séries/canais não eram clicáveis no toque.
- `Icons.Filled.Sort` deprecado migrado para `Icons.AutoMirrored.Filled.Sort`.
- Ícone de notificação na status bar agora é a marca TartaTV (T+V) em vez de um placeholder genérico de TV.
- Markdown dos docs (README/ARCHITECTURE/DEVELOPMENT/CHANGELOG) passa em `markdownlint`: code fences com linguagem, listas com blank line ao redor, subseções de fluxos de uso convertidas para `####`.

## [Versões anteriores]

Ver `git log --oneline` para histórico anterior. Releases marcadas como `v*` no GitHub Releases têm APK assinado anexado.
