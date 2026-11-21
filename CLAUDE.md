# Instruções gerais — pasta Desenvolvimento

Vale pra qualquer projeto novo, clonado ou existente dentro desta pasta. Sobrescreve o comportamento padrão nos pontos abaixo.

## Princípios de engenharia

1. **Sem compatibilidade retroativa.** O que ficou obsoleto, deleta direto — sem camada de compatibilidade, sem migração, sem fallback pro comportamento antigo.
2. **A implementação mais simples que resolve a necessidade atual.** Sem abstração preventiva, sem camada de configuração que ninguém pediu ainda.
3. **Camadas longas, não largas.** Primeiro uma versão mínima rodando ponta a ponta, depois adiciona por cima. Nunca desmontar algo que já funciona por causa de complexidade que ainda não terminou.
4. **Componentes modulares, com separação de responsabilidade clara.**
5. **Priorizar biblioteca madura e mantida.** Só reescrever do zero com motivo explícito.
6. **Olhar o que as dependências do projeto já fazem antes de adicionar pacote novo ou escrever do zero.** Não assumir que a lib não tem o que precisa sem checar primeiro.
7. **Decisão de arquitetura pensando em longo prazo.** Não aceitar "por enquanto faz assim, depois a gente muda" como solução.
8. **Ver como produtos maduros já resolveram o mesmo problema** e usar padrão validado — não inventar a roda do zero.

## Contribuindo para projetos open source de terceiros

Quando clonarmos uma ferramenta de terceiros pra testar/usar e acharmos um bug real (não cosmético):

1. **Corrigir localmente primeiro**, confirmar que resolve com um teste real (não só leitura de código).
2. Se for uma correção genuína (não específica do nosso uso), considerar contribuir de volta.
3. **Fluxo de fork** (repo de terceiro, sem permissão de escrita):
   - `gh repo fork <owner>/<repo> --clone=false` — cria o fork sem re-clonar se já temos um clone local.
   - No clone local: `git remote rename origin upstream` + `git remote add origin https://github.com/<seu-usuario>/<repo>.git`.
   - Um branch por bug/fix lógico — não bundlar correções não relacionadas numa PR só, mesmo que estejam no mesmo arquivo.
4. **Testar antes de abrir a PR** — rodar o código de verdade, não assumir que o diff está certo.
5. **Descrição da PR:** Problema (causa raiz, não só sintoma) → Fix → Testing (o que foi rodado pra confirmar). Direto, sem enrolação.

## Zero atribuição de IA em commits, PRs e repositórios — sempre

Vale pra **qualquer** repositório, nosso ou de terceiros: commits e PRs **nunca** têm menção a Claude/IA — sem `Co-Authored-By: Claude`, sem "Generated with Claude Code", sem qualquer referência, em lugar nenhum (mensagem de commit, descrição de PR, comentário, README, changelog). O commit é assinado só com o `git config user.name`/`user.email` do Ícaro. Isso substitui o padrão de commit default deste ambiente (que normalmente adiciona co-autoria de IA) — aqui, nunca. Motivo: polui o histórico e vira propaganda não pedida.

## Comentários no código

Regra padrão já é "sem comentário, a menos que o porquê não seja óbvio" — mas em PRs pra terceiros isso é ainda mais estrito: se a descrição da PR já explica o motivo da mudança, o código **não** repete a explicação. Comentário só sobrevive se for algo que um leitor do diff, sem ler a PR, precisaria saber pra não reintroduzir o bug (ex. uma linha, nunca um parágrafo).

## Ambiente

- `gh` CLI instalado e autenticado (conta `icaromol`) — usar pra fork/PR em vez de instruir o usuário a fazer manualmente pelo navegador, exceto no passo de autorização do device flow (isso é sempre manual, é o login dele).
- Git Bash (não WSL — não está instalado). `uv` instalado em `~/.local/bin`, pode não estar no `PATH` da sessão — checar e usar caminho completo se preciso.

---

# uvc-tv-cam — project notes

Tiny Kotlin app that turns the Sala TV's USB webcam into a LAN camera (MJPEG over HTTP, basic auth) for Home Assistant. Plan and status: `docs/PLAN.md`. Device/TCL facts and undo commands: `docs/DEVICE.md`.

- **No AI attribution anywhere in this repo** (commits, docs, code) — template rule above.
- Talk to Ícaro in Brazilian Portuguese; code and docs in English. Light tests only.
- **Build in Docker only** (`scripts/build.sh`); no JDK/SDK on the WSL host. Install on the TV with `scripts/install.sh`.
- Target: TCL 55C725, Android 11 (SDK 30), `armeabi-v7a`, **2 GB RAM / ~440 MB free**. Memory targets: < 40 MB PSS idle, < 70 MB streaming.
- Camera2 external camera id `100` (JPEG straight from the camera, no encoding in the app). `/dev/video0` is not reachable from ADB (uid 2000, no root).
- Android 11 *while-in-use* rule: the camera foreground service must be started while the activity is visible; `BootReceiver` launches `MainActivity` (needs `appops SYSTEM_ALERT_WINDOW allow`), which starts the service.
- TCL kills background apps (`com.tcl.guard`, `TclAppBoot`). If the service can't stay alive, stop and report; **no heavier system changes without Ícaro's explicit OK**.
- The TV must keep running QuickBars (`dev.trooped.tvquickbars`); never regress it. The TV never makes sound from this app.
- TV over ADB: `adb connect 192.168.18.151:5555`.
