# TEK BROWSER — GATTEK

Protótipo Android instalável do **TEK BROWSER**, com visual preto AMOLED/prata ou roxo, barra de endereços, abas e downloads via Android DownloadManager.

## Status do código

- **Navegação real:** Android System WebView (que utiliza Chromium). **Ainda NÃO é um fork de Chromium completo.**
- **Dois temas:** TEK Black (padrão) e TEK Purple, persistidos localmente.
- **Abas:** até oito abas, para reduzir pressão de RAM no Galaxy M12.
- **Downloads:** usa DownloadManager do Android, via HTTPS. Não utiliza o TEK Download Engine multiconexão nesta versão.
- **Segurança:** limita acesso local, bloqueia mixed content e ativa Safe Browsing. É versão alfa e precisa de testes e atualizações.

## Gerar APK (automático)

1. Abra a aba [Actions](../../actions) deste repositório.
2. Entre em **Build TEK BROWSER APK**.
3. Abra a execução mais recente ou clique em **Run workflow**.
4. Quando terminar com sucesso, na seção **Artifacts** baixe **TEK-BROWSER-0.1.0-alpha-debug**.
5. Extraia o ZIP do artefato para obter o arquivo **app-debug.apk** e instale em um aparelho Android de teste.

A execução é acionada também por pushes na branch main. O APK é um build **debug** assinado pelo Android Gradle Plugin; não é uma versão de produção/Play Store. Evite usar a versão alfa para sites sensíveis até os testes de segurança.

## Compilar localmente

Requer Android SDK (API 35 e build-tools 35), JDK 17 e Gradle 8.9.

```sh
gradle assembleDebug
```

APK: app/build/outputs/apk/debug/app-debug.apk

## Próximas etapas

- Implementar o TEK Download Engine multiconexão (1 a 32 partes) com estado persistente, gerenciamento de cookies/autenticação, armazenamento MediaStore e serviço em primeiro plano.
- Tela nativa de downloads, histórico e favoritos.
- UI e motor completo baseados em fork do Chromium, para substituir o WebView.
- Testes automatizados e avaliações de segurança no Galaxy M12.

**Projeto:** GATTEK · TEK BROWSER 0.1.0-alpha.
