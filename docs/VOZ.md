# Comando de voz (#52)

Benefício **Premium** (`PremiumFeature.VOICE`, em todos os planos). Vale para TV, celular, tablet e
central multimídia. Os comandos são em português, seja qual for o idioma da interface.

## 1. Arquitetura

```
 Microfone do app ──► reconhecedor do Android (RecognizerIntent, pt-BR) ─┐
 Assistente: "tocar X" ─► MediaSession / MEDIA_PLAY_FROM_SEARCH ─────────┤ texto
 adb: action.VOICE_COMMAND ──────────────────────────────────────────────┘
                                                                          ▼
                        VoiceCommandParser (frase → comando) ─► VoiceResolver (comando → catálogo)
                                                                          │
 Deep link tartatv:// ─► ExternalRequest ─────────────────────────────────┤
                                                                          ▼
                        VoiceHost: PIN, perfil infantil, Premium, escolha entre parecidos
                                        │                         │
                                        ▼                         ▼
                              PlayerControls (player)      HomeScreen (aba, categoria, busca)

 Volante, Bluetooth, fones, assistente ("pausar", "próximo") ─► MediaSession ─► PlayerControls
```

| Peça | Arquivo |
|---|---|
| Frases aceitas | `voice/VoiceCommandParser.kt` (testes em `VoiceCommandParserTest`) |
| Semelhança de nomes ("sport tv" = SporTV, ignora HD/FHD/BR) | `voice/NameMatcher.kt` |
| Busca no catálogo | `voice/VoiceResolver.kt` |
| Intents e deep links | `voice/ExternalRequest.kt` |
| Microfone, diálogos e execução | `voice/VoiceHost.kt` |
| Sessão de mídia | `ui/player/PlayerSession.kt` |
| Controle parental das entradas externas | `data/cache/ContentGuard.kt` |

A MediaSession nasce e morre com o player, não com a tela: continua ativa no mini-player, no PiP e
na volta do standby.

## 2. Comandos

| Fala | Chega como | Ação |
|---|---|---|
| "próximo canal", "passa o canal", "canal seguinte" | `NextChannel` · `onSkipToNext` | Próximo canal, episódio ou filme |
| "canal anterior", "voltar canal" | `PreviousChannel` · `onSkipToPrevious` | Canal anterior; em filme, volta ao início |
| "canal 5", "ir para o canal cento e cinco" | `ChannelNumber` | Abre pelo número mostrado na lista |
| "Globo", "abrir Globo", "canal Globo" | `Open` · `onPlayFromSearch` | Abre; se houver parecidos, pergunta qual |
| "abrir o filme Matrix" | `Open(MOVIE)` | Abre o filme |
| "assistir a série Dark" | `Open(SERIES)` | Abre a Busca com o nome |
| "categoria esportes", "canais de notícias", "filmes de terror" | `Category` | Abre a categoria |
| "mostrar esportes" | `Category`, senão `Open` | Categoria; se não existir, procura o canal |
| "filmes", "abrir favoritos", "ao vivo", "início" | `Section` | Troca de aba |
| "buscar Harry Potter" | `Search` · `ACTION_SEARCH` | Abre a Busca |
| "pausar", "parar" | `Pause` · `onPause`/`onStop` | Pausa |
| "continuar", "play" | `Play` · `onPlay` | Retoma |
| "silenciar", "tirar o som" / "ativar o som" | `Mute` / `Unmute` | Mudo do sistema |
| "alterar áudio", "trocar legenda" | `Tracks` | Abre o seletor de faixas |

Sem resultado, o app avisa na tela e o player continua como estava.

**Conteúdo adulto:** trancado, não aparece nos resultados por nome nem na escolha. Por número ou
deep link, pede o PIN. No perfil infantil, só abre o que o perfil libera.

## 3. Pontos de entrada

- Botão de microfone no player e na Busca. Some se o aparelho não tiver reconhecimento de voz.
- Teclas `KEYCODE_SEARCH` e `KEYCODE_VOICE_ASSIST`, quando o sistema as entrega ao app.
  Com um diálogo aberto, a tecla de busca é ignorada.
- Android TV com dois reconhecedores do Google: o app usa o da TV (`com.google.android.katniss`), a
  menos que o usuário tenha escolhido um padrão.
- Deep links (abertos também por navegador, sem Premium):
  - `tartatv://canal/{número ou nome}`
  - `tartatv://categoria/{nome}`
  - `tartatv://play?kind=LIVE&id={streamId}&title={nome}` (cards da tela inicial)
- Busca global da Android TV: `tv/SearchSuggestionsProvider.kt`. Nunca mostra conteúdo adulto.

## 4. Testes por ADB

```bash
P=com.iptv.app/.MainActivity

# Fala simulada (exige Premium ativo)
adb shell "am start -n $P -a com.iptv.app.action.VOICE_COMMAND --es texto 'próximo canal'"
adb shell "am start -n $P -a com.iptv.app.action.VOICE_COMMAND --es texto 'categoria esportes'"
adb shell "am start -n $P -a com.iptv.app.action.VOICE_COMMAND --es texto 'silenciar'"

# Deep links — funcionam com o app fechado
adb shell am start -a android.intent.action.VIEW -d tartatv://canal/5
adb shell am start -a android.intent.action.VIEW -d tartatv://canal/globo
adb shell am start -a android.intent.action.VIEW -d tartatv://categoria/esportes

# Assistente e busca do sistema
adb shell "am start -n $P -a android.media.action.MEDIA_PLAY_FROM_SEARCH --es query 'globo'"
adb shell "am start -n $P -a android.intent.action.SEARCH --es query 'globo'"

# Sessão de mídia (volante, Bluetooth, assistente)
adb shell cmd media_session dispatch next
adb shell cmd media_session dispatch previous
adb shell cmd media_session dispatch pause
adb shell cmd media_session dispatch play
adb shell dumpsys media_session | grep -A 12 tartatv   # estado, título e categoria
```

## 5. Limitações

| O app controla | Depende do sistema ou do fabricante |
|---|---|
| Microfone dentro do app | Existir um serviço de reconhecimento de voz no aparelho |
| O que cada frase faz | Para onde vai o botão de microfone do controle: em geral, o assistente |
| Responder a "pausar" e "próximo" pela MediaSession | O assistente encaminhar o comando ao app que está tocando |
| Aparecer na busca global da TV | O launcher consultar apps instalados fora da loja |
| Deep links com o app fechado | O assistente montar o link a partir da fala |

- **App Actions (`shortcuts.xml`) ficou de fora:** o Google só as habilita para
  [apps publicados na Play Store](https://developer.android.com/develop/devices/assistant/get-started),
  e o TartaTV é instalado por APK.
- O Google está trocando o Assistente pelo Gemini nas TVs; o comportamento com apps de terceiros pode
  mudar sem aviso. O microfone do app não depende disso.
- TVs com áudio por HDMI/passthrough e volume fixo podem ignorar "silenciar".
