# TEK BROWSER — GATTEK

Protótipo Android do **TEK BROWSER**.

## 0.2.0-alpha

- Interface reprojetada, mais próxima do conceito GATTEK: preto AMOLED/prata ou preto/roxo.
- Barra de endereço exibida ao navegar (sem barra duplicada na tela inicial).
- Novo conjunto de ícones vetoriais desenhados em Canvas (não dependem de emoji/fontes do telefone).
- Barra inferior limpa e transparente, botão central TEK prateado/roxo.
- Página inicial responsiva, atalhos redesenhados, realces discretos.
- Até oito abas, pesquisa, voltar/avançar, atualizar, compartilhar.
- Tema selecionável pelo menu e salvo em preferências.
- Downloads HTTPS com Android DownloadManager.

## Limitações

Este app ainda **não contém o Chromium completo independente** — a navegação é realizada pelo Android System WebView (base Chromium). O TEK Download Engine multiconexão planejado (até 32 conexões) **não está integrado**. Os testes locais em aparelhos ainda precisam ser realizados.

## Como baixar o APK

Abra a guia [Actions](../../actions), selecione o workflow **Build TEK BROWSER APK** e baixe o artefato da última execução com sucesso. Extraia o arquivo APK do ZIP.

O APK produzido automaticamente é um **debug build**, destinado a testes. Evite usar o protótipo para navegação sensível.

## Construção local

Requer Android SDK API 35, JDK 17 e Gradle 8.9.

```shell
gradle assembleDebug
```

Saída: `app/build/outputs/apk/debug/app-debug.apk`.

GATTEK — TEK BROWSER.
