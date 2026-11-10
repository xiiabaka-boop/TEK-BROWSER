# TEK BROWSER — GATTEK

## Versão 0.4.0-alpha (experimental)

O TEK BROWSER é um aplicativo Android com motor de renderização **Android System WebView**.

### Interface e navegação
- Tela de abas **em grade de duas colunas e tela cheia**, com cartões conectados aos WebViews reais, captura de prévias quando disponível, alternância, fechamento, criação e encerramento de todas as abas.
- **TEK Menu** desenhado em uma folha inferior com temas TEK Black (AMOLED/prata) e TEK Purple (preto/roxo).
- Barra inferior escondida enquanto o teclado está aberto no Android 11+.
- Favoritos e histórico SQLite da versão 0.3 permanecem integrados.
- Modo privado em processo separado permanece experimental.

### Downloads
- **Tela de downloads independente**, com lista de arquivos semelhante à organização do Chrome: agrupamento por dia, pesquisa, filtros, progresso, velocidade estimada, menu de ações, abertura dos arquivos concluídos e remoção de registros.
- Motor TEK HTTPS em primeiro plano com escolha de 1, 4, 8, 16 ou 32 conexões por HTTP Range quando o servidor suportar.
- Corrigido cancelamento de arquivo temporário enquanto o download estava escrevendo.
- Sugestão para Galaxy M12: começar com 4 ou 8 conexões. 32 pode criar carga alta e falhar dependendo do servidor.
- Limitações: downloads de alguns servidores protegidos, links temporários, autenticações especiais e retomadas após troca de recurso ainda podem falhar. A velocidade é estimada pela diferença entre leituras periódicas.

### TEK Shields e Extensions
- **TEK Shields básico**, com listas locais de domínios de anúncios/rastreadores, opção de ativar/desativar cada categoria, exceções por site e contador de recursos bloqueados na página.
- Esse bloqueador **não é equivalente ao Brave Shields**: não executa regras EasyList/filtragem cosmética e pode deixar anúncios ou causar problemas em sites.
- **TEK Extensions Inspector**: reconhece e lê manifestos em arquivos CRX, XPI, ZIP ou manifest.json via seletor de arquivos Android. Mostra nome, versão, permissões e sites declarados.
- O inspetor **não instala nem executa** extensões: o Android WebView não possui as APIs de extensão do Chromium desktop.

### Instalação
APK de debug via [Actions](../../actions) — workflow "Build TEK BROWSER APK", artefato 0.4.0-alpha. Aplicativo não homologado para navegação sensível. A assinatura de debug pode exigir desinstalar a versão antiga se for diferente, o que apagará seus dados locais.

### Compilação
Android SDK 35, JDK 17, Gradle 8.9: `gradle assembleDebug`.

**GATTEK • TEK BROWSER**
