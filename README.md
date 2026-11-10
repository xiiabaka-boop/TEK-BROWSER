# TEK BROWSER — GATTEK

Protótipo Android do **TEK BROWSER**. Build atual: **0.3.0-alpha**.

## Funcionalidades nesta versão
- Navegação pelo Android System WebView, com temas TEK Black e TEK Purple.
- Favoritos organizados por pastas, edição, exclusão e busca, salvos em SQLite.
- Histórico local com busca, exclusão individual e limpeza.
- Abas gerenciáveis (máximo 8) com seleção, fechamento, reordenação e restauração básica de URLs.
- TEK Private em **processo separado com perfil WebView distinto**; não salva histórico no SQLite normal. Usa cache LOAD_NO_CACHE e limpa cookies/dados de sites no início e encerramento habitual. **Ainda é experimental**: saída abrupta/crash pode comprometer limpeza final. Download privado desativado nesta versão.
- TEK Download Engine experimental: 1/4/8/16/32 conexões configuráveis; consulta HEAD para detectar Content-Length e Accept-Ranges; download paralelo por HTTP Range quando suportado, fallback para uma conexão; gravação temporária no espaço do app, publicação em Downloads/TEK BROWSER pelo MediaStore; painel de progresso, pausa, retomada e cancelamento.
- Proteção experimental integrada para alguns hosts de rastreamento, opcional. **Não há suporte à instalação de extensões Chrome/Firefox.**

## Limitações importantes
- A navegação usa o **Android System WebView**, não uma distribuição Chromium independente.
- **Modo privado não é anonimato online**: sites, rede e provedor ainda podem observar conexões.
- As abas restauram URLs (não o estado exato dos formulários).
- Downloads autenticados que dependam de cookies podem precisar ser reiniciados após encerramento do processo. Pausa e retomada dependem do suporte a Range e do recurso não ter mudado.
- O motor multiconexão, gerenciamento de memória e processo privado **precisam de testes no Galaxy M12**. Evite dados sensíveis neste build alpha.
- O downloader usa uma fila de arquivos, com um download por vez e até 32 conexões dentro de cada arquivo.

## APK
Abra [Actions](../../actions), selecione **Build TEK BROWSER APK** e baixe o artefato da execução mais recente com sucesso. Extraia o APK do ZIP. Este APK usa assinatura de debug.

## Compilação
Android SDK API 35, Java 17, Gradle 8.9: `gradle assembleDebug`.

GATTEK • TEK BROWSER
