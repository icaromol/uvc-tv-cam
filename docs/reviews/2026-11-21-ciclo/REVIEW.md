# Code review — uvc-tv-cam — 2026-11-21

## Veredito

O app está em bom estado para o tamanho que tem: auth fail-closed com comparação em tempo constante, câmera aberta sob demanda com ref-count e um contador de geração que descarta callbacks atrasados. Nenhum achado crítico ou alto. Três padrões se repetem:
1. A validação das duas portas de entrada de config (HTTP e `ConfigReceiver`) é frouxa ou inconsistente.
2. No ciclo de vida do serviço, alguns caminhos de erro escapam de `onCreate` e, com `START_STICKY`, viram crash loop.
3. A documentação se afastou do código. O `docs/PLAN.md` foi copiado do repo home-server e ficou com links quebrados e uma seção Design desatualizada.

O repo não tem nenhum teste.

## Escopo

- 5 commits, `3d6c180..e705c9c`, do commit raiz ao HEAD (`main`, em dia com `origin/main`).
- 5 de 5 com análise, 0 sem análise.
- 13 achados brutos: 3 descartados por "ainda presente: não" e 10 revalidados contra o HEAD. Todos os 10 se sustentam.
- O que rodei para revalidar:
  - simulação do limitador de fps;
  - `javap` no `ktor-server-cio-jvm-3.6.1` (para saber se `start()` pode lançar exceção síncrona);
  - inspeção da imagem `uvc-tv-cam-build` e do volume `uvc-tv-cam-gradle`;
  - leitura de `~/dev/home-server/docs/home-assistant/packages/tv_camera.yaml`.

## Achados

| id | severidade | categoria | onde (HEAD) | commits de origem | tipo |
|---|---|---|---|---|---|
| A1 | média | bug | `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraHttpServer.kt:72-76` | 093fe5a | auto |
| A2 | baixa | bug (robustez) | `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraService.kt:63-84` | 7d3f340 | auto |
| A3 | baixa | bug | `app/src/main/kotlin/dev/icaromol/uvctvcam/ConfigReceiver.kt:15`; `CameraService.kt:76-84` | d4261fd | auto |
| A4 | baixa | bug | `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraHttpServer.kt:100-106` | d4261fd | auto |
| A5 | baixa | bug | `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraSource.kt:168,182-190,258-272` | 093fe5a | auto |
| A6 | baixa | docs / regra-do-projeto | `docs/PLAN.md:36-37` | e705c9c | auto |
| A7 | baixa | docs / regra-do-projeto | `README.md:48`; `docs/PLAN.md:5,15,60,61,72` | e705c9c | auto |
| A8 | baixa | simplificação | `docker/Dockerfile:4,12,17-20` | 3d6c180 | auto |
| A9 | baixa | observabilidade | `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraHttpServer.kt:146` | 093fe5a | decisão |
| A10 | baixa | simplificação / testes | `CameraHttpServer.kt:110-113`; `ConfigReceiver.kt:12-18` | d4261fd | decisão |

**A1 · O limitador de fps entrega bem menos que o fps configurado.**
- O filtro é `if (now - lastSentAt < 1000L / fps) return@collect; lastSentAt = now`. Ele reancora no horário de chegada do frame, então qualquer jitter de 1 ms descarta um frame inteiro.
- Simulei o algoritmo com limite de 10 fps:

  | câmera | atual | com agendamento |
  |---|---|---|
  | 10 fps, ±5 ms de jitter | 6,58 fps | 10,0 fps |
  | 15 fps | 7,52 fps | 10,0 fps |
  | 30 fps, ±3 ms | 8,50 fps | 10,0 fps |

- O PLAN registra "~7.5 fps effective at 720p" com `fps = 10`, o que bate com a linha de 15 fps.

**A2 · `server.start()` sem tratamento de erro.**
- `CameraHttpServer(...).also { it.start() }` (linha 71) não está protegido.
- `javap` confirma que `CIOApplicationEngine.start(boolean)` faz `runBlockingBridge { startSuspend }`, que espera o deferred de startup e chama `throwOnFailure`. Ou seja, uma falha de startup, como um bind perdido na janela entre o pré-check e o bind real, sobe síncrona por `onCreate`. O processo morre e o `START_STICKY` o reinicia, podendo repetir o ciclo.

**A3 · Porta inválida via ADB leva a crash loop persistente.**
- `ConfigReceiver` grava `port` sem validar.
- Com `--ei port 70000` ou `-1`, `InetSocketAddress(port)` em `portIsFree()` lança `IllegalArgumentException`, que não é pega (o catch só cobre `IOException`) e escapa de `onCreate`. O valor fica salvo no SharedPreferences, então o loop sobrevive a reinícios.
- Com `port 0`, o Ktor sobe numa porta efêmera e o HA perde a câmera sem nenhum erro. Abaixo de 1024, um app sem root não consegue fazer bind.
- Relacionado ao A2: o fix F2 transforma o crash em retry com `lastError`, e o F3 impede que o valor ruim seja gravado.

**A4 · `/enabled` aceita valor não booleano.**
- `optBoolean` do org.json do Android devolve `false` para qualquer valor que não seja Boolean nem a string "true"/"false". Assim `{"enabled": 1}`, `{"enabled": "on"}` e `{"enabled": null}` desligam a câmera e respondem 200.
- O HA manda `{"enabled": true}` e `{"enabled": false}` literais (`tv_camera.yaml:13,21`), então deixar a checagem estrita não quebra nada.

**A5 · `size` do `/status` fica com valor velho.**
- `streamSize = size` (linha 168) é gravado antes da checagem `gen != generation` (linha 183), e `close()` nunca zera o campo.
- Com `camera_open: false`, `/status` continua mostrando o tamanho da última sessão.

**A6 · Seção Design do PLAN contradiz o código, mas o status diz DONE.**
- `POST /enabled {on|off}`: o código exige `{"enabled": true|false}`.
- "waits for the 3rd frame": `SETTLE_FRAMES = 12`.
- Campos do `/status`: a seção está incompleta (o README está certo).
- `StateFlow<ByteArray?>`: o código usa `StateFlow<Frame?>`.
- `HttpServer`: a classe se chama `CameraHttpServer`.

**A7 · Caminhos do repo home-server quebrados.**
- Os arquivos reais estão sob `docs/home-assistant/` (`ls ~/dev/home-server` só tem `docs/` e `hermes/`).
- No README:48, `packages/tv_camera.yaml` não existe nesse caminho, e o package usa um `rest` **binary_sensor**, não um "REST sensor".
- No PLAN, a linha 5 cita `HANDOFF-TV.md` sem caminho. As linhas 15, 60, 61 e 72 têm links markdown relativos (`HANDOFF-TV.md`, `packages/cameras.yaml`, `automations/cameras/local.yaml`, `cameras/README.md`) que apontam para arquivos inexistentes neste repo. Os quatro existem em `~/dev/home-server/docs/home-assistant/`.

**A8 · O Dockerfile instala um Gradle que nunca é usado.**
- `/opt/gradle` tem 149 MB na imagem.
- `scripts/build.sh` roda `./gradlew`, e o wrapper (8.14.8) já mantém sua própria distribuição em `/gradle-cache/wrapper/dists/gradle-8.14.8-bin` (confirmado no volume `uvc-tv-cam-gradle`).

**A9 · `/status` publica `pss_mb`.** O PLAN diz que o PSS oscila entre 24 e 63 MB só por causa de páginas de arquivo recuperáveis e que "private dirty is the number to watch". Ver "Precisam de decisão".

**A10 · Validação de size/fps duplicada, com semântica diferente nos dois lugares, e sem teste.**
- O HTTP rejeita fps fora de 1..30 com 400. O receiver faz `coerceIn`.
- `--es fps 10` faz `getInt` devolver 0, que vira 1 sem nenhum aviso.
- Size inválido é ignorado em silêncio no receiver. Ver "Precisam de decisão".

## Plano de fixes

Um item = um commit. Nenhum commit leva atribuição de IA (regra do `CLAUDE.md`).

O projeto não tem testes. A verificação comum a todos os fixes de código é **`scripts/build.sh`**, que compila no Docker e precisa de `.env` e `~/.config/uvc-tv-cam/release.jks`, ambos presentes nesta máquina. Deve terminar sem erro e atualizar `app/build/outputs/apk/release/app-release.apk`.

As checagens marcadas "na TV" exigem `scripts/install.sh` (TV em `192.168.18.151:5555`) e as credenciais do `.env` (`set -a; . ./.env; set +a`). Se a TV não estiver acessível, rode só o build e deixe registrado que a checagem na TV ficou pendente.

### F1 · Pacing do MJPEG por agendamento fixo
- Achados: A1
- Arquivos: `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraHttpServer.kt`
- Mudança:
  1. Na linha 72, trocar `var lastSentAt = 0L` por `var nextAt = 0L`.
  2. Trocar as linhas 75-76 (o `if (now - lastSentAt < 1000L / config.fps) return@collect` e o `lastSentAt = now`) por:
     ```kotlin
     if (now < nextAt) return@collect
     val interval = 1000L / config.fps
     nextAt = maxOf(nextAt + interval, now - interval)
     ```
  3. Não mexer em mais nada do bloco. O intervalo continua sendo recalculado a cada frame, então mudanças de fps via `/settings` seguem valendo.
- Verificação:
  1. `scripts/build.sh` passa.
  2. Na TV: `curl -s -u "$TVCAM_USER:$TVCAM_PASS" --max-time 20 http://192.168.18.151:8080/stream.mjpg | grep -ac 'Content-Type: image/jpeg'`. Com `fps = 10`, deve dar ≥ 180 (antes do fix fica em torno de 150).
- Mensagem de commit: `fix(stream): pace MJPEG frames on a fixed schedule so jitter does not drop the effective fps`

### F2 · Falhas no start do servidor viram retry, não crash
- Achados: A2 (e a metade "crash" do A3)
- Arquivos: `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraService.kt`
- Mudança:
  1. Mudar a assinatura para `private fun portIsFree(port: Int): Boolean` e usar `InetSocketAddress(port)` no lugar de ler `ConfigStore` lá dentro. O catch de `IOException` continua igual e o comentário da linha 75 fica.
  2. Reescrever `startServer()` assim:
     ```kotlin
     private fun startServer() {
         val src = source ?: return
         val port = ConfigStore.config.value.port
         val error = try {
             if (portIsFree(port)) {
                 val s = CameraHttpServer(src, port)
                 try {
                     s.start()
                 } catch (e: Exception) {
                     runCatching { s.stop() }
                     throw e
                 }
                 server = s
                 null
             } else {
                 "port $port in use"
             }
         } catch (e: Exception) {
             "server start failed: ${e.message}"
         }
         lastError = error
         if (error != null) {
             Log.e(TAG, error)
             main.postDelayed(::startServer, SERVER_RETRY_MS)
         }
     }
     ```
  3. O `onDestroy` não muda: o `removeCallbacksAndMessages(null)` já cancela o retry.
- Verificação:
  1. `scripts/build.sh` passa.
  2. Na TV, **antes de aplicar o F3**:
     - `adb -s 192.168.18.151:5555 shell am broadcast -n dev.icaromol.uvctvcam/.ConfigReceiver -a dev.icaromol.uvctvcam.CONFIG --ei port 70000`
     - `adb -s 192.168.18.151:5555 shell am force-stop dev.icaromol.uvctvcam`
     - `adb -s 192.168.18.151:5555 shell am start -n dev.icaromol.uvctvcam/.MainActivity`
     - Esperado: `adb -s 192.168.18.151:5555 shell pidof dev.icaromol.uvctvcam` devolve o mesmo pid ao longo de 15 s, e `adb -s 192.168.18.151:5555 logcat -d -s uvc-service` mostra `server start failed: ... port out of range` repetindo a cada 5 s.
  3. Restaurar com o mesmo broadcast usando `--ei port 8080`, depois `force-stop` e `am start`, e confirmar que `curl -u "$TVCAM_USER:$TVCAM_PASS" http://192.168.18.151:8080/status` responde 200.
- Mensagem de commit: `fix(service): retry instead of crashing when the HTTP server fails to start`

### F3 · `ConfigReceiver` aceita só porta válida
- Achados: A3
- Arquivos: `app/src/main/kotlin/dev/icaromol/uvctvcam/ConfigReceiver.kt`
- Mudança:
  1. Adicionar `import android.util.Log`.
  2. Antes de `ConfigStore.update`, calcular:
     ```kotlin
     val port = if (extras.containsKey("port")) extras.getInt("port") else null
     if (port != null && port !in 1024..65535) Log.w("uvc-config", "ignoring invalid port $port")
     ```
  3. Trocar a linha `port = ...` dentro do `copy` por `port = port?.takeIf { it in 1024..65535 } ?: it.port,`.
- Verificação:
  1. `scripts/build.sh` passa.
  2. Na TV: mandar o broadcast com `--ei port 70000`. `adb -s 192.168.18.151:5555 logcat -d -s uvc-config` deve mostrar `ignoring invalid port 70000`.
  3. Depois de `am force-stop` e `am start`, `curl -u "$TVCAM_USER:$TVCAM_PASS" http://192.168.18.151:8080/status` deve continuar respondendo 200 na porta 8080.
- Mensagem de commit: `fix(config): ignore out-of-range ports from the ADB config receiver`

### F4 · `/enabled` exige booleano JSON
- Achados: A4
- Arquivos: `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraHttpServer.kt`
- Mudança: trocar as linhas 102-103 (`if (!body.has("enabled")) ...` e `val enabled = body.optBoolean("enabled")`) por uma única linha:
  ```kotlin
  val enabled = body.opt("enabled") as? Boolean ?: return@post badRequest(call)
  ```
- Verificação:
  1. `scripts/build.sh` passa.
  2. Na TV:
     - `curl -s -o /dev/null -w '%{http_code}\n' -u "$TVCAM_USER:$TVCAM_PASS" -X POST -d '{"enabled": 1}' http://192.168.18.151:8080/enabled` deve devolver `400`, e `/status` deve continuar com `"enabled": true`.
     - O mesmo comando com `-d '{"enabled": true}'` deve devolver `200`.
- Mensagem de commit: `fix(http): reject non-boolean values on POST /enabled`

### F5 · `streamSize` só vale para a sessão atual
- Achados: A5
- Arquivos: `app/src/main/kotlin/dev/icaromol/uvctvcam/CameraSource.kt`
- Mudança:
  1. Em `startSession`, apagar a linha 168 (`streamSize = size`).
  2. No bloco `synchronized(lock)` das linhas 182-190, logo depois de `reader = imageReader`, adicionar `streamSize = size`.
  3. Em `close()`, junto dos outros resets (depois de `reader = null`), adicionar `streamSize = null`.
- Verificação:
  1. `scripts/build.sh` passa.
  2. Na TV:
     - Com um stream aberto (`curl ... /stream.mjpg` em outro terminal), `/status` mostra `"size": "1280x720"`.
     - 15 s depois de fechar o último cliente, `/status` mostra `"camera_open": false` e `"size": null`.
- Mensagem de commit: `fix(camera): clear the reported stream size when the camera closes`

### F6 · Documentação alinhada ao código e ao repo home-server
- Achados: A6, A7
- Arquivos: `docs/PLAN.md`, `README.md`
- Mudança:
  1. Em `docs/PLAN.md:36`, trocar `StateFlow<ByteArray?>` por `StateFlow<Frame?>`.
  2. Em `docs/PLAN.md:37`, trocar `` `HttpServer` `` por `` `CameraHttpServer` ``, "waits for the 3rd frame so exposure settles" por "waits for 12 frames so exposure settles", "(JSON: enabled, clients, size, fps, uptime, PSS)" por "(JSON, fields listed in the README endpoint table)" e `` `POST /enabled` `{on|off}` `` por `` `POST /enabled` `{"enabled": true|false}` ``.
  3. Em `docs/PLAN.md:5`, trocar "see home-server `HANDOFF-TV.md`" por "see home-server `docs/home-assistant/HANDOFF-TV.md`".
  4. Nas linhas 15, 60, 61 e 72 do `docs/PLAN.md`, remover os links markdown relativos e deixar o texto como código com o caminho completo no home-server:
     - `[`HANDOFF-TV.md`](HANDOFF-TV.md)` vira `home-server `docs/home-assistant/HANDOFF-TV.md``;
     - `[`packages/cameras.yaml`](packages/cameras.yaml)` vira `` `docs/home-assistant/packages/cameras.yaml` ``;
     - `[`automations/cameras/local.yaml`](automations/cameras/local.yaml)` vira `` `docs/home-assistant/automations/cameras/local.yaml` ``;
     - `[`cameras/README.md`](cameras/README.md)` vira `` `docs/home-assistant/cameras/README.md` ``.
  5. Em `README.md:48`, trocar "a REST sensor on `/status`" por "a REST binary_sensor on `/status`" e "`packages/tv_camera.yaml` in the home-server repo" por "`docs/home-assistant/packages/tv_camera.yaml` in the home-server repo".
- Verificação:
  1. `grep -nE '\]\((HANDOFF-TV|packages/|automations/|cameras/)' docs/PLAN.md` não retorna nada.
  2. `grep -n 'on|off\|3rd frame\|ByteArray' docs/PLAN.md` não retorna nada.
  3. `ls ~/dev/home-server/docs/home-assistant/{HANDOFF-TV.md,packages/cameras.yaml,packages/tv_camera.yaml,automations/cameras/local.yaml,cameras/README.md}` lista os 5 arquivos.
- Mensagem de commit: `docs: align PLAN design with the code and fix home-server paths`

### F7 · Tirar do Dockerfile o Gradle que não é usado
- Achados: A8
- Arquivos: `docker/Dockerfile`
- Mudança:
  1. Apagar a linha `ARG GRADLE_VERSION=8.14.8`.
  2. Apagar o bloco `RUN curl -fsSL -o /tmp/gradle.zip ... && rm /tmp/gradle.zip` (linhas 17-20).
  3. Na linha `PATH=`, tirar o `/opt/gradle/bin:`, deixando `PATH=/opt/android-sdk/cmdline-tools/latest/bin:$PATH`.
- Verificação:
  1. `scripts/build.sh` passa. Ele já roda `docker build` e recria a imagem.
  2. `docker run --rm uvc-tv-cam-build sh -c 'command -v gradle || echo absent'` imprime `absent`.
- Mensagem de commit: `build(docker): drop the unused standalone Gradle install`

## Precisam de decisão

### A9 · Qual número de memória o `/status` publica (`pss_mb`)
O `/status` publica `Debug.getPss()`. O próprio PLAN diz que esse número oscila entre 24 e 63 MB por causa de páginas limpas recuperáveis e que o private dirty é o número a acompanhar. As metas do `CLAUDE.md`, porém, estão escritas em PSS ("< 40 MB PSS idle, < 70 MB streaming"). O HA não consome `pss_mb`: o `tv_camera.yaml` só lê `enabled`.
- **Opção a:** manter como está. A meta continua em PSS e o número segue ruidoso.
- **Opção b:** trocar `pss_mb` por `private_dirty_mb` (`Debug.MemoryInfo().also(Debug::getMemoryInfo).totalPrivateDirty / 1024`) e reescrever as metas do `CLAUDE.md` e do README em private dirty (medido: ~18 MB idle, ~23 MB streaming).
- **Opção c:** publicar os dois.
- **Recomendação:** b. A regra "sem compatibilidade retroativa" pede trocar, não acumular, e ninguém consome o campo. A redefinição da meta de memória fica com você. `getMemoryInfo` também lê smaps, então o custo por request é parecido. Se incomodar, guardar o valor em cache por alguns segundos.

### A10 · Validação de config duplicada e sem teste
O HTTP e o `ConfigReceiver` validam size e fps cada um do seu jeito: 400 contra `coerceIn` ou silêncio. Um `--es fps 10` vira fps 1 sem aviso.
- **Opção a:** deixar como está.
- **Opção b:** criar em `Config.kt` uma função única (por exemplo `parseSize(String): Pair<Int, Int>?` e `isValidFps(Int)`), usada pelos dois pontos. O receiver passaria a ignorar e logar fps inválido em vez de fazer coerce. Mais um teste JVM pequeno: adicionar `testImplementation("junit:junit:4.13.2")` e rodar `scripts/build.sh testReleaseUnitTest`.
- **Opção c:** fazer a extração de b sem teste.
- **Recomendação:** b. É exatamente a lógica pura que um "light test" cobre. Mas a escolha implica duas decisões suas: a semântica do receiver (rejeitar em vez de corrigir) e a primeira dependência de teste do repo.

## Descartados

| origem | achado | motivo |
|---|---|---|
| 3d6c180 A1 | Câmera exposta na LAN sem auth | Ainda presente: não. Corrigido em d4261fd: todas as rotas estão em `authenticate(AUTH)` e a auth é fail-closed sem senha (`CameraHttpServer.kt:39-52`). |
| 3d6c180 A2 | `runCatching` em volta de `server.start()` não pegava a falha de bind assíncrona do CIO | Ainda presente: não. Mitigado em 7d3f340 pelo pré-check de porta com retry (`CameraService.kt:63-84`). O caminho síncrono que sobrou virou o A2. |
| 7d3f340 A1 | Watchdog antigo podia derrubar a sessão nova | Ainda presente: não. Corrigido em d4261fd: `watchStalls(gen)` e `lostIfCurrent(gen, …)` checam a geração (`CameraSource.kt:226-256`). |
