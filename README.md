# TEK BROWSER — GATTEK

## 0.5.0-alpha (versão experimental)

Navegador Android gratuito, sem anúncios próprios, criado pela **GATTEK**.
O código-fonte deste aplicativo é mantido em um repositório privado. Componentes de terceiros, incluindo o Android System WebView, conservam suas respectivas licenças.

### Novidades da 0.5.0-alpha
- **Aparência e temas**: seis paletas escuras (Black, Purple, Blue, Red, Green, Gold), com seletor visual e prévia; a escolha fica salva no dispositivo.
- **Menu com ícones vetoriais**: desenhados em Canvas para manter a aparência consistente em diferentes fontes e aparelhos.
- **Acesso rápido personalizável**: adicionar, editar, remover e reordenar atalhos na página inicial por toque prolongado, com ícones favicon dos próprios sites; armazenados localmente.
- **Sugestões de pesquisa**: Google Suggest em tempo real na página inicial e na barra nativa, além de histórico local; opção para desativar sugestões online no menu. Se ativado, o texto digitado é enviado ao Google para obter sugestões.
- **Pesquisa por imagem**: menu de imagens no toque prolongado em páginas HTTPS com pesquisa por URL no Google Lens, cópia, compartilhamento e download. Imagens da galeria podem ser enviadas aos aplicativos compatíveis instalados via compartilhamento. Não há API nativa pública do Lens integrada.
- **Teclado**: detecção adicional baseada em área visível para ocultar completamente a barra inferior quando o teclado virtual aparecer, inclusive na página inicial.
- **Downloads**: notificações individuais por arquivo com percentual, velocidade aproximada, progresso, Pausar/Continuar/Cancelar. Gerenciador de downloads e multi-conexões preservados.

### Recursos existentes
- Abas reais de WebView com prévias, troca e fechamento.
- Favoritos, histórico, sessão privada experimental e TEK Shields básico.
- Downloads HTTPS via HTTP Range com 1, 4, 8, 16 ou 32 conexões de acordo com o servidor.
- Leitura de manifestos CRX/XPI/ZIP (sem instalar extensões no WebView).

### Limitações e privacidade
- O motor é o Android System WebView, não uma implementação completa do Chrome ou Brave.
- TEK Shields é um bloqueador local básico de domínios, sem filtros cosméticos EasyList.
- Downloads e retomadas ainda podem falhar conforme os servidores. Teste integridade de arquivos grandes depois de concluir.
- Ícones dos atalhos são buscados no próprio domínio do atalho (favicon). Sugestões online, quando habilitadas, são consultadas ao Google.
- O modo privado está em desenvolvimento; não use esta versão alpha para dados sensíveis.
- É necessário testar no dispositivo antes de distribuir amplamente.

### Instalação e compilação
Artefato APK de depuração em [GitHub Actions](../../actions). Android SDK 35, Java 17, Gradle 8.9: gradle assembleDebug.
Para publicar na Play Store, ainda será necessário criar release AAB assinada, política de privacidade, testes e cumprir os requisitos do Google Play.

**GATTEK • TEK BROWSER — grátis, sem anúncios próprios**
