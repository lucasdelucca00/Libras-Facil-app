# Libras Fácil — Android

Aplicativo Android nativo em **Kotlin** para receber textos em português, consultar uma API de geração de glosas de Libras e reproduzir os sinais com o avatar **VLibras**.

Uma única tela reúne avatar, texto original, glosa, frases rápidas e botão de tradução. Não há microfone, gravação nem transcrição de áudio.

> Projeto experimental. A qualidade depende do modelo e do prompt do servidor, da compatibilidade com o dicionário do VLibras e de avaliação linguística. O aplicativo não garante tradução correta nem substitui intérpretes.

## Funcionalidades

- Ação nativa **Traduzir em Libras** ao selecionar texto (`ACTION_PROCESS_TEXT`).
- Entrada manual, colagem, frases rápidas e compartilhamento de texto (`ACTION_SEND`).
- Requisições assíncronas com estados de carregamento, sucesso e erro.
- Exibição do texto original e da glosa na mesma tela.
- Avatar Unity/WebGL em WebView, controle de velocidade e ampliação.
- Repetição da última glosa sem uma nova chamada ao servidor.
- Demonstração com exemplos fixos identificados, sem inferência de LLM.
- Limite de 500 caracteres, sem cortar silenciosamente o texto.

O menu depende de o aplicativo de origem oferecer ações nativas de processamento de texto. O foco inicial é seleção em páginas web. Não há captura universal de telas, OCR, extração automática de PDFs ou widget flutuante sobre outros aplicativos.

## Fluxo

```mermaid
flowchart TD
    A[Texto selecionado, compartilhado ou digitado] --> B[Validar até 500 caracteres]
    B --> C{Variante instalada}
    C -->|demo| D[Exemplos fixos locais: sem LLM]
    C -->|debug ou release| E[POST na API configurada]
    E --> F[Servidor executa modelo e prompt]
    F --> G[JSON com status e glosa]
    D --> H{Resultado aceito pelo app?}
    G --> H
    H -->|Não| I[Mostrar erro, abstenção ou revisão]
    H -->|Sim| J[Mostrar glosa e aguardar player]
    K[Abertura da tela] --> L[Carregar Unity e WebGL na WebView]
    L --> J
    J --> M[Enviar glosa ao player VLibras]
    M --> N[Carregar animações e reproduzir sinais]
    N -->|Repetir sem novo POST| M
```

O avatar começa a carregar ao abrir a tela e pode carregar em paralelo à API. O app envia a glosa diretamente ao player, sem solicitar uma segunda tradução de português ao tradutor do widget VLibras.

## Tecnologias e requisitos

| Componente | Configuração |
| --- | --- |
| Plataforma | Kotlin e layouts XML nativos |
| Android mínimo | Android 8.0 / API 26 |
| SDK de compilação e destino | API 37 |
| Android Gradle Plugin | 9.1.1, com Kotlin integrado |
| Gradle Wrapper | 9.3.1, com checksum da distribuição |
| JVM do daemon Gradle | JDK 25, definido em `gradle/gradle-daemon-jvm.properties` |
| Compatibilidade Java do código | Java 17 |
| Estado | ViewModel, SavedStateHandle, StateFlow e Lifecycle |
| Rede | OkHttp 4.12.0, Gson 2.11.0 e coroutines 1.10.2 |
| Avatar | WebView com JavaScript, DOM Storage e WebGL |
| Testes | JUnit 4, MockWebServer, coroutines-test e Node.js |

É necessário acesso à internet para baixar dependências e carregar os serviços do VLibras. A variante conectada também precisa alcançar a API. Node.js é necessário somente para os testes JavaScript, não para compilar o Android.

## Clonar e executar

```bash
git clone https://github.com/lucasdelucca00/Libras-Facil-app.git
cd Libras-Facil-app
```

### Android Studio

1. Abra a pasta raiz clonada, onde está `settings.gradle.kts`.
2. Configure um SDK com a plataforma API 37. O ambiente original usa o pacote `platforms/android-37.0` e Build Tools 36.0.0.
3. Sincronize o Gradle. O projeto define JDK 25 para o daemon e inclui URLs para seu provisionamento automático, que exige acesso à rede.
4. Em **Build Variants**, escolha `demo` para exemplos locais ou `debug` para a API.
5. Execute em um celular com depuração USB ou emulador com WebView e suporte a WebGL.

### Terminal

Android Studio é opcional. Configure `ANDROID_HOME` e `JAVA_HOME` para suas instalações. O ambiente original inicia o wrapper com JDK 21 e executa o daemon em JDK 25.

Windows/PowerShell:

```powershell
# Ajuste os caminhos para sua instalação.
$env:ANDROID_HOME = 'C:\Android\Sdk'
$env:JAVA_HOME = 'C:\Java\jdk-25'
.\gradlew.bat assembleDemo assembleDebug
```

Linux/macOS, com SDK e JDK configurados:

```bash
./gradlew assembleDemo assembleDebug
```

Também é possível configurar `sdk.dir` em um `local.properties` local, ignorado pelo Git.

| Variante | APK gerado | Comportamento |
| --- | --- | --- |
| `demo` | `app/build/outputs/apk/demo/app-demo.apk` | Exemplos fixos, sem chamada à API |
| `debug` | `app/build/outputs/apk/debug/app-debug.apk` | Consulta a API configurada |

Ambas usam `br.edu.librasfacil.finalapp`: instalar uma substitui a outra quando as assinaturas forem compatíveis. São builds de desenvolvimento; não há configuração de assinatura de produção. APKs e chaves não são versionados.

Para instalar usando o `adb` do SDK:

```bash
adb install -r app/build/outputs/apk/demo/app-demo.apk
```

### Script do ambiente original

`Abrir.ps1` atende à estrutura local `Libras/.android-tooling`, com SDK, Gradle e AVD `LibrasFacil_API36` já preparados. Essas ferramentas não acompanham o repositório; o script não é um instalador universal de SDK ou emulador.

Nesse ambiente:

```powershell
.\Abrir.ps1                         # Demonstração
.\Abrir.ps1 -Recompilar             # Recompila e abre a demonstração
.\Abrir.ps1 -Servidor -Recompilar   # Recompila e abre a versão da API
```

O renderizador padrão do script é `swiftshader`. Após fechar o emulador existente, é possível testar `-Renderizador host`, `swangle` ou `auto`. Isso afeta o emulador de desenvolvimento, não o APK instalado em um celular.

## Como usar

### Seleção em uma página web

1. Selecione um trecho em um navegador Android compatível.
2. Abra as opções adicionais da seleção, quando necessário.
3. Escolha **Traduzir em Libras**.
4. O app abre a mesma tela, captura `Intent.EXTRA_PROCESS_TEXT` e inicia a tradução.

### Entrada manual

Digite ou cole o texto e toque em **Traduzir para Libras**. Após uma resposta aceita, o app mostra a glosa e a encaminha ao avatar assim que o player estiver pronto. O botão de repetição reutiliza a glosa, sem executar novamente o modelo.

### Demonstração

A tela mostra um aviso de exemplos fixos. Estão cadastradas as três frases rápidas e `Eu fui ao banco sacar dinheiro.`. Textos fora dos exemplos recebem uma explicação; não são enviados à API nem recebem uma tradução substituta inventada.

A demonstração **não é totalmente offline**: player e animações continuam dependendo de internet pública. Os exemplos servem para testar o fluxo e não equivalem a validação linguística.

## Configuração e contrato da API

Edite `gradle.properties` e recompile:

```properties
LIBRAS_API_BASE_URL=https://libras-facil-utfpr.duckdns.org/
LIBRAS_API_PATH=traduzir
LIBRAS_API_TEXT_FIELD=texto_portugues
LIBRAS_API_FALLBACK_IP=
LIBRAS_MAX_TEXT_CHARS=500
```

Os valores entram no `BuildConfig` durante a compilação. Alterar o arquivo não modifica um APK já instalado. Também é possível sobrescrever propriedades no build:

```powershell
.\gradlew.bat assembleDebug -PLIBRAS_API_BASE_URL=https://sua-api.example/ -PLIBRAS_API_PATH=traduzir -PLIBRAS_API_TEXT_FIELD=texto_portugues
```

### API pública configurada

```http
POST /traduzir
Content-Type: application/json
Accept: application/json

{"texto_portugues":"Eu fui ao banco sacar dinheiro."}
```

Exemplo observado em **30/11/2026**, para diagnóstico, não como tradução validada:

```json
{
  "status": "ok",
  "glosa_candidata": "EU AO BANCO SACAR DINHEIRO [PASSADO]",
  "glossa": "EU AO BANCO SACAR DINHEIRO [PASSADO]",
  "abstencao": false,
  "motivo_abstencao": ""
}
```

O app prioriza `glosa_candidata` e aceita `glossa` como alternativa. Campos adicionais são ignorados pelo DTO atual. Abstenção, revisão humana, status inesperado e glosa vazia não são reproduzidos automaticamente. Há bloqueios de alguns marcadores internos, mas não validação lexical completa.

Na inspeção de 30/11/2026, o status estava em `GET /`, a documentação em `/docs` e o contrato em `/openapi.json`; `/health` retornou 404. A disponibilidade e a implementação dependem de quem opera o servidor.

### Alternativa via Tailscale

O cliente também permite o contrato anteriormente fornecido pela equipe:

```properties
LIBRAS_API_BASE_URL=https://seu-servidor.sua-tailnet.ts.net/
LIBRAS_API_PATH=v1/traduzir
LIBRAS_API_TEXT_FIELD=texto
LIBRAS_API_FALLBACK_IP=
```

Request: `{"texto":"Eu fui ao banco sacar dinheiro."}`. Resposta esperada: `status`, `glosa_candidata` e `motivo_abstencao`.

O dispositivo precisa de rota e autorização na rede Tailscale. Um IPv4 opcional de fallback só é usado se a resolução do hostname falhar, preservando a URL HTTPS, o SNI e a validação de certificado. Isso não substitui VPN nem concede acesso à rede.

O manifesto permite HTTP para configurações de desenvolvimento, como `http://100.x.y.z:8000/`. O padrão é HTTPS e não há código para ignorar erros de certificado.

### Timeouts e limites

- Conexão: **30 s**; leitura: **120 s**; escrita: **30 s**; chamada completa: **150 s**.
- Sem repetição automática de POST em falhas de conexão.
- Trocar a seleção cancela a requisição anterior e evita publicar uma resposta antiga.
- Até **500 caracteres**, contados como pontos de código Unicode, sem truncamento silencioso.

Não há divisão automática de documentos. Aumentar o limite exige alinhar também validação do backend, contexto do modelo, tokens gerados e tempo de inferência.

## Origem da glosa e do modelo

Este repositório contém o **cliente Android**. Não contém pesos, servidor FastAPI, infraestrutura Terraform nem notebook Colab.

Em 30/11/2026, a API pública declarou `unsloth/Llama-3.2-1B-Instruct`. O notebook corrigido do projeto, mantido separadamente, configurava `meta-llama/Llama-3.1-8B-Instruct` em 4 bits, com system prompt e exemplos few-shot, sem treinamento adicional dos pesos.

O app transmite o texto, não o prompt do notebook. Modelo carregado, instruções, hardware e parâmetros de geração precisam ser confirmados no servidor. A declaração da API não comprova o uso do mesmo pipeline do Colab.

## Integração com VLibras

`VLibrasPlayer.kt` carrega o HTML/JavaScript de `assets/` e abre o player oficial em um iframe. A glosa é escapada como JSON antes de `evaluateJavascript`. O documento local usa `postMessage` com destino definido e valida origem e janela dos eventos recebidos. Não há `addJavascriptInterface` exposta ao iframe remoto.

O comando de reprodução é `PlayerManager.playNow`. O player consulta as animações no dicionário configurado. A comunicação usa uma interface interna da implementação oficial hospedada, que pode mudar.

Referências:

- [Projeto VLibras](https://www.gov.br/governodigital/pt-br/acessibilidade-e-usuario/vlibras)
- [Código oficial da integração web](https://github.com/spbgovbr-vlibras/vlibras-web-browsers)
- [Player hospedado](https://vlibras.gov.br/app/unity/index.html)
- [Catálogo consultado no diagnóstico](https://dicionario2.vlibras.gov.br/static/TREES/2018.3.1.json)

O uso dos serviços não implica vínculo ou endosso institucional ao aplicativo. Código e serviços de terceiros permanecem sujeitos aos respectivos termos e licenças.

## Limitações conhecidas

- **Soletração:** tokens sem sinal correspondente podem ser soletrados; também é preciso investigar falhas de download das animações.
- **Validação lexical ausente:** o Android ainda não consulta o catálogo antes de reproduzir. No teste do banco, `AO` e `[PASSADO]` não constavam como identificadores no catálogo consultado.
- **Qualidade da glosa:** para “Bom dia, como vai?”, a API retornou `BOM DIA EU VAI [PASSADO]`, acrescentando informação ausente na entrada. Corrigir somente o player não resolve esse problema.
- **Latência da API:** duas chamadas em 30/11/2026 levaram 13,1 s e 12,1 s. Incluem rede e backend; não são benchmark nem tempo isolado de GPU.
- **Carregamento do avatar:** os três arquivos principais observados somavam cerca de 20 MB, além dos sinais. Há cache HTTP, mas uma nova WebView reinicializa o motor 3D.
- **WebGL:** disponibilidade e desempenho dependem do aparelho, WebView e renderizador. O emulador AOSP usado no desenvolvimento exigiu configuração gráfica específica, que não é requisito universal de celulares.
- **Linguagem:** não há garantia de correção gramatical, expressões não manuais ou referenciação espacial.

Não remova marcadores ou substitua palavras cegamente: isso pode alterar o significado. As próximas etapas são alinhar prompt, validação lexical e avaliação linguística, além de medir separadamente inferência e tempo até o primeiro sinal.

Veja o [diagnóstico detalhado](docs/diagnostico-2026-11-30.json) e o [fluxograma Mermaid](docs/fluxo-atual.mmd). São observações datadas, sujeitas a mudanças dos serviços.

## Estrutura

```text
app/
  src/main/
    AndroidManifest.xml
    java/br/edu/librasfacil/finalapp/
      domain/       # Resultados e política de texto
      network/      # DTOs, API, DNS e exemplos locais
      ui/           # Activity, ViewModel e estado
      player/       # WebView e comunicação com o avatar
    assets/         # HTML e JavaScript locais
    res/            # Layout único, temas e ícones
  src/test/         # Testes Kotlin/JVM
docs/               # Fluxograma e diagnóstico
tests/              # Testes da ponte JavaScript
gradle/             # Wrapper e JVM do daemon
Abrir.ps1           # Atalho do ambiente original
gradle.properties   # API e limites
```

## Testes

Windows:

```powershell
.\gradlew.bat assembleDemo assembleDebug testDebugUnitTest lintDebug lintDemo
node --test .\tests\player.test.cjs
```

No Linux/macOS, use `./gradlew` e caminhos com `/`.

Os testes Kotlin cobrem contrato HTTP, interpretação de resultados, abstenção, limites Unicode, timeout sem repetição, cancelamento, DNS e exemplos locais. Os testes JavaScript cobrem a fila de glosas, eventos de origem não confiável, cancelamento e indisponibilidade de WebGL.

Os testes usam respostas locais controladas e não exigem o servidor de produção. Não validam qualidade linguística nem animação completa no dispositivo. Há avisos de lint relacionados, entre outros pontos, a textos no layout e manutenção de dependências.

## Solução de problemas

| Sintoma | Verificação |
| --- | --- |
| Ação ausente na seleção | Verifique suporte a `PROCESS_TEXT`, opções adicionais ou use compartilhar/colar |
| Só algumas frases funcionam | Confira o aviso de demonstração; instale `debug` para usar a API |
| HTTP 404 ou 422 | Confira URL, endpoint e campo `texto_portugues`/`texto`; recompile |
| Timeout | Verifique conectividade, disponibilidade e inferência do servidor |
| Falha de HTTPS | Confira hostname e certificado |
| Avatar não carrega | Confira internet, WebView, WebGL e acesso aos domínios VLibras/CDN; tente recarregar |
| Muitos termos soletrados | Compare glosa e catálogo; investigue prompt e downloads dos sinais |
| SDK não encontrado | Configure `ANDROID_HOME` ou `local.properties` |
| Assinatura incompatível | Builds de máquinas distintas podem usar chaves debug diferentes; considere a perda de dados antes de desinstalar a versão anterior |

## Dados, contribuição e licenças

Na variante conectada, o texto é enviado ao servidor configurado. A reprodução envolve serviços remotos do VLibras. Retenção e logs do backend devem ser definidos por quem administra esses serviços.

Não coloque tokens, senhas, arquivos `.env`, chaves de assinatura ou credenciais no repositório ou em `BuildConfig`: valores compilados no APK não são segredos. Caches, SDK, APKs e configurações locais são ignorados pelo Git.

Para contribuir, descreva o problema e o comportamento esperado, mantenha a separação entre API e demonstração e execute os testes pertinentes. Mudanças no contrato e no vocabulário do player devem ser documentadas e verificadas com respostas reais e avaliação linguística.

Este repositório ainda não define uma licença própria de distribuição do código do aplicativo. As licenças das dependências e do VLibras não são substituídas por esta publicação.
