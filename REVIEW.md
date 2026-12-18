# Revisões do tv-calibrator-android

Histórico das revisões semanais automáticas (rotina agendada). A mais recente fica no topo; nada é apagado.

## Revisão 18/12/2026

**Base:** `main` em `8b43b9b` (15/12), versão `0.2.1` (`TV-Cal-Probe-v0.2.1.apk` em `dist/`, 15/12). Execução
sem supervisão; nenhum código foi alterado.

### Resumo

Todas as ações da revisão de 15/12 estão resolvidas, então esta rodada fez uma revisão nova, focada no que
mudou em `48bd77c` ("v0.2.1: review 15/12 fixes (T5-T8)") e `09e366b` (teste do arquivo danificado).
Nenhuma vulnerabilidade nem achado de prioridade Alta ou Média; dois achados de prioridade Baixa.

- **Testes:** o PC agora tem o JDK 25 do Android Studio (`jbr`) e o cache do Gradle. `gradlew --offline
  :calibrationkit:test :app:testDebugUnitTest` terminou com BUILD SUCCESSFUL e todas as tarefas
  UP-TO-DATE, ou seja, o código atual já foi testado: `:calibrationkit:test` 35 testes e
  `:app:testDebugUnitTest` 17 testes, 0 falhas (resultados de 15/12, 13:45 UTC, depois de `48bd77c`).
- O que foi conferido e está ok: `startOver()` não chama `load()`, então `startOverWithOpenedCamera()`
  mantém a câmera nova; `inProgress` fica falso depois do After (a sessão ganha `finished`), então uma
  troca de câmera entre calibrações só reassocia a calibração, sem aviso falso; `useDemo` recarrega a
  câmera salva e o `LaunchedEffect` reabre a câmera; `badFile()` só devolve um nome livre e `Files.move`
  sem `REPLACE_EXISTING` não sobrescreve; arquivos antigos sem `cameraId` continuam carregando;
  `rootProject.file` no `storeFile` bate com o README; CHANGELOG com a seção `0.2.1`.

### Achados

#### Alta

Nenhum.

#### Média

Nenhum.

#### Baixa

| # | Onde | Problema | Etapas propostas |
|---|------|----------|------------------|
| T9 | `app/src/main/java/tvcal/probe/GuideStore.kt` (`GuideSession`/`GuideState`), `GuidedScreen.kt:274` (`cameraOpened`) | O id da câmera fica só no estado geral. Quando a câmera muda fora de uma calibração em andamento, `cameraOpened` troca `calibrationCamera` e as sessões terminadas do histórico (medidas com a câmera anterior) passam a parecer da câmera nova; a comparação entre sessões pode misturar sensores sem que a tela diga. | 1. Guardar `cameraId` em cada `GuideSession` (nulo nas antigas). 2. No histórico, mostrar a câmera de cada sessão ou avisar quando duas sessões comparadas usaram câmeras diferentes. 3. Teste de ida e volta em `GuideStoreTest`. |
| T10 | `GuideStore.kt` (`read()`, `badFile()`) | Cada leitura falha deixa um `camera.json.bad-<data>-<hora>` novo e nada os remove; só dá para ver ou apagar pelo `adb`. Arquivos pequenos, mas acumulam se o JSON continuar ilegível (por exemplo, depois de uma mudança de formato). | Manter só os N mais recentes (ex.: 5) ao criar um novo, ou listar os `.bad-*` na tela do Calibrate com opção de apagar. |

### Plano de ações

- [x] **Etapa 1 (próxima versão, 0.2.2):** T9 (câmera por sessão no histórico), com teste. Feito na v0.2.2:
  `GuideSession.cameraId`, câmera ao lado da data no histórico e aviso quando há sessões de câmeras
  diferentes (`historyCameras`); 3 testes em `GuideStoreTest`.
- [x] **Etapa 2:** T10 (limite ou limpeza dos `.bad-*`). Feito na v0.2.2: `pruneBad` mantém os 5 mais
  recentes (`KEEP_BAD`), ordenando por data, hora e número; 2 testes em `GuideStoreTest`.

### Status das ações da revisão anterior (15/12/2026)

| Item | Status | Evidência |
|---|---|---|
| Etapa 1 — T8 (versão 0.2.1 e CHANGELOG) e T7 (`rootProject.file`) | ✅ Feito | `48bd77c` (PR #2, 15/12): `gradle.properties`, `CHANGELOG.md`, `app/build.gradle.kts`, README |
| Etapa 2 — T5 (câmera da calibração, com aviso) e T6 (`.bad` sem sobrescrever) | ✅ Feito | `48bd77c` + `09e366b`: `cameraId`, `mixesCameras`, `cameraOpened`, `badFile`; 4 testes novos em `GuideStoreTest` |
| Ambiente — JDK 25 para rodar os testes | ✅ Feito | `java` do Android Studio no PATH; testes do app e do `calibrationkit` passam (ver Resumo) |
| Processo — destino de `docs/REVISAO.md` | ✅ Feito | O arquivo não existe mais na pasta (removido); o resumo dele está na seção de 30/11 abaixo |

## Revisão 15/12/2026

**Base:** `main` em `c5205ec` (01/12, "Review fixes: release key, shared meter camera, save warnings, app
tests"), versão `0.2.0` em `gradle.properties` com as mudanças em "Unreleased" no CHANGELOG. Execução sem
supervisão; nenhum código foi alterado.

### Resumo

As quatro ações da revisão de 30/11 (T1 a T4) foram resolvidas em `c5205ec`, então esta rodada fez uma
revisão nova, focada no que mudou nesse commit (assinatura de release, câmera do medidor compartilhada,
`GuideStore` e testes do app). Nenhuma vulnerabilidade nem achado de prioridade Alta ou Média.

- **Testes não executados:** o PC não tem `java` no PATH nem cache do Gradle (`~/.gradle/caches`), e rodar o
  build exigiria baixar dependências. A revisão de 30/11 registrou `:calibrationkit:test` com 35 testes OK.
- O que foi conferido e está ok: `keystore.properties` está no `.gitignore` (junto de `*.jks` e
  `*.keystore`); a conversão dos nomes para variáveis de ambiente gera `TVCAL_STORE_FILE`,
  `TVCAL_STORE_PASSWORD`, `TVCAL_KEY_ALIAS` e `TVCAL_KEY_PASSWORD`, como diz o README; o release só usa a
  chave de debug quando falta algum dos quatro valores, com aviso na tarefa `apk`; `Files.move` com
  `ATOMIC_MOVE` é compatível com o `minSdk = 31`; o Measure só chega ao `!!` depois de checar que a lista de
  câmeras não está vazia; `meterCameraId()` cai na primeira câmera quando a escolhida não serve mais.

### Achados

#### Alta

Nenhum.

#### Média

Nenhum.

#### Baixa

| # | Onde | Problema | Etapas propostas |
|---|------|----------|------------------|
| T5 | `app/src/main/java/tvcal/probe/GuideStore.kt:48` (`file()`), `MainActivity.kt` (`pickCamera`) | A calibração guiada é salva num único `camera.json`, sem o id da câmera. Agora que a câmera escolhida no Measure vale também para o Calibrate, trocar de câmera no meio retoma as rodadas medidas com a câmera anterior e mistura leituras de sensores e matrizes diferentes, sem aviso. | 1. Guardar o id da câmera em `GuideState`. 2. Ao carregar, se o id for outro, avisar na tela (`TipRow`) e oferecer recomeçar, ou usar um arquivo por câmera (`camera-<id>.json`). 3. Teste em `GuideStoreTest`. |
| T6 | `GuideStore.kt` (`read()`) | Um arquivo ilegível vai para `<nome>.bad` com `REPLACE_EXISTING`: uma segunda falha apaga o `.bad` anterior, que pode ser o único com a calibração boa. | Usar um nome com data/hora (`camera.json.bad-20261215-0900`) ou não substituir um `.bad` existente. |
| T7 | `app/build.gradle.kts` (`signingConfigs`, `storeFile = file(...)`) | `file()` no módulo `app` resolve caminho relativo a partir de `app/`, mas o `keystore.properties` fica na raiz. Um `storeFile=tvcal-release.jks` relativo aponta para `app/tvcal-release.jks` e o build falha com "keystore not found". | Trocar por `rootProject.file(...)` ou dizer no README que o caminho deve ser absoluto (o exemplo já é). |
| T8 | `gradle.properties`, `CHANGELOG.md` | As correções de 01/12 estão em "Unreleased", com a versão ainda em `0.2.0`: um APK gerado agora sai como `TV-Cal-Probe-v0.2.0.apk`, igual ao anterior. | Ao gerar o próximo APK, subir para `0.2.1` e renomear a seção do CHANGELOG. |

### Plano de ações

- [x] **Etapa 1 (próxima versão, 0.2.1):** T8 (versão e CHANGELOG) e T7 (`rootProject.file`). Feito em 15/12 no PR https://github.com/srcamarda/tv-calibrator-android/pull/2 (merge em 15/12).
- [x] **Etapa 2:** T5 (calibração guiada por câmera, com aviso ao trocar) e T6 (`.bad` sem sobrescrever), com testes em `GuideStoreTest`. Feito em 15/12 no PR https://github.com/srcamarda/tv-calibrator-android/pull/2 (merge em 15/12).
- [ ] **Ambiente (opcional):** instalar o JDK 25 no PC, ou rodar os testes onde o build já funciona, para confirmar `:calibrationkit:test` e `:app:testDebugUnitTest`.
- [ ] **Processo:** decidir o destino de `docs/REVISAO.md` (relatório de 30/11, não rastreado no git). O conteúdo está resumido abaixo; pode ser commitado ou removido.

### Status das ações da revisão anterior (30/11/2026)

| Item | Status | Evidência |
|---|---|---|
| T1 — release assinado com a chave de debug | ✅ Feito | `c5205ec`: `keystore.properties`/`TVCAL_*`, aviso na tarefa `apk`, README |
| T2 — Calibrate e Live sempre na primeira câmera | ✅ Feito | `c5205ec`: `pickedCamera`/`meterCameraId` em `MainActivity.kt`, usado em `GuidedScreen.kt` e `LiveScreen.kt` (ver T5) |
| T3 — falha ao salvar a calibração sem aviso | ✅ Feito | `c5205ec`: `GuideStore.save` devolve o erro e `GuidedScreen` mostra `storeProblem` |
| T4 — sem testes no módulo do app | ✅ Feito | `c5205ec`: `GuideStoreTest.kt` e `MeterCameraTest.kt` |

## Revisão 30/11/2026 (resumo, migrado de `docs/REVISAO.md`)

Base `2661de6` (v0.2.0). `:calibrationkit:test` com 35 testes, 0 falhas. Nenhuma vulnerabilidade: manifest só
com `CAMERA`, `allowBackup="false"`, sem rede nem segredos no repositório; leitura de DNG validada (cabeçalho,
limite de IFDs, tags grandes ignoradas); arquivos do app em `getExternalFilesDir`. Achados, todos de
prioridade Baixa: T1 (release com a chave de debug), T2 (Calibrate/Live sempre na primeira câmera), T3
(falha ao salvar a calibração guiada engolida) e T4 (app sem testes). Todos resolvidos em `c5205ec` (01/12).
