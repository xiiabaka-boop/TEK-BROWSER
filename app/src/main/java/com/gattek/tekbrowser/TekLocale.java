package com.gattek.tekbrowser;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Map;

/** Local language preference for TEK's primary interface; does not translate websites. */
public final class TekLocale {
    public static final String[] NAMES={"Português (Brasil)","English","Español","Français","Deutsch","Italiano","日本語","简体中文"};
    public static final String[] CODES={"pt","en","es","fr","de","it","ja","zh-CN"};
    public static final String[] SPEECH={"pt-BR","en-US","es-ES","fr-FR","de-DE","it-IT","ja-JP","zh-CN"};
    private static final Map<String,String[]> WORDS=new HashMap<>();
    static {
        WORDS.put("aba",new String[]{"tab","pestaña","onglet","Tab","scheda","タブ","标签页"});
        WORDS.put("abas",new String[]{"tabs","pestañas","onglets","Tabs","schede","タブ","标签页"});
        WORDS.put("Nova aba",new String[]{"New tab","Nueva pestaña","Nouvel onglet","Neuer Tab","Nuova scheda","新しいタブ","新标签页"});
        WORDS.put("Fechar aba",new String[]{"Close tab","Cerrar pestaña","Fermer l'onglet","Tab schließen","Chiudi scheda","タブを閉じる","关闭标签页"});
        WORDS.put("Página inicial",new String[]{"Home page","Página de inicio","Page d'accueil","Startseite","Pagina iniziale","ホームページ","主页"});
        WORDS.put("Fechar todas as abas",new String[]{"Close all tabs","Cerrar todas las pestañas","Fermer tous les onglets","Alle Tabs schließen","Chiudi tutte le schede","すべてのタブを閉じる","关闭所有标签页"});
        WORDS.put("Abas",new String[]{"Tabs","Pestañas","Onglets","Tabs","Schede","タブ","标签页"});
        WORDS.put("Início",new String[]{"Home","Inicio","Accueil","Start","Home","ホーム","主页"});
        WORDS.put("Downloads",new String[]{"Downloads","Descargas","Téléchargements","Downloads","Download","ダウンロード","下载"});
        WORDS.put("Fechar",new String[]{"Close","Cerrar","Fermer","Schließen","Chiudi","閉じる","关闭"});
        WORDS.put("Nova aba privada",new String[]{"New private tab","Nueva pestaña privada","Nouvel onglet privé","Neuer privater Tab","Nuova scheda privata","新しいプライベートタブ","新建无痕标签页"});
        WORDS.put("Pesquisar em modo privado",new String[]{"Search privately","Buscar en privado","Rechercher en privé","Privat suchen","Cerca in privato","プライベート検索","无痕搜索"});
        WORDS.put("Sessão privada",new String[]{"Private session","Sesión privada","Session privée","Private Sitzung","Sessione privata","プライベートセッション","无痕会话"});
        WORDS.put("Sessão isolada",new String[]{"Isolated session","Sesión aislada","Session isolée","Isolierte Sitzung","Sessione isolata","独立したセッション","隔离会话"});
        WORDS.put("Abas privadas",new String[]{"Private tabs","Pestañas privadas","Onglets privés","Private Tabs","Schede private","プライベートタブ","无痕标签页"});
        WORDS.put("Pesquisar ou digitar URL",new String[]{"Search or enter URL","Buscar o escribir URL","Rechercher ou saisir une URL","Suchen oder URL eingeben","Cerca o inserisci URL","検索またはURLを入力","搜索或输入网址"});
        WORDS.put("Pesquisar ou digitar endereço",new String[]{"Search or enter address","Buscar o escribir dirección","Rechercher ou saisir une adresse","Suchen oder Adresse eingeben","Cerca o inserisci indirizzo","検索またはアドレス入力","搜索或输入地址"});
        WORDS.put("Pesquisa por voz",new String[]{"Voice search","Búsqueda por voz","Recherche vocale","Sprachsuche","Ricerca vocale","音声検索","语音搜索"});
        WORDS.put("Traduzir página",new String[]{"Translate page","Traducir página","Traduire la page","Seite übersetzen","Traduci pagina","ページを翻訳","翻译网页"});
        WORDS.put("Idioma do aplicativo",new String[]{"App language","Idioma de la aplicación","Langue de l'application","App-Sprache","Lingua dell'app","アプリの言語","应用语言"});
        WORDS.put("Selecionar idioma",new String[]{"Select language","Seleccionar idioma","Choisir la langue","Sprache wählen","Seleziona lingua","言語を選択","选择语言"});
        WORDS.put("Idioma da tradução",new String[]{"Translation language","Idioma de traducción","Langue de traduction","Übersetzungssprache","Lingua di traduzione","翻訳先言語","翻译目标语言"});
        WORDS.put("Extensão detectada",new String[]{"Extension detected","Extensión detectada","Extension détectée","Erweiterung erkannt","Estensione rilevata","拡張機能を検出","检测到扩展程序"});
        WORDS.put("Verificar compatibilidade",new String[]{"Check compatibility","Comprobar compatibilidad","Vérifier la compatibilité","Kompatibilität prüfen","Verifica compatibilità","互換性を確認","检查兼容性"});
        WORDS.put("Gerenciar abas",new String[]{"Manage tabs","Gestionar pestañas","Gérer les onglets","Tabs verwalten","Gestisci schede","タブを管理","管理标签页"});
        WORDS.put("Favoritos",new String[]{"Bookmarks","Marcadores","Favoris","Lesezeichen","Preferiti","ブックマーク","书签"});
        WORDS.put("Histórico",new String[]{"History","Historial","Historique","Verlauf","Cronologia","履歴","历史记录"});
        WORDS.put("Aparência e temas",new String[]{"Appearance and themes","Aspecto y temas","Apparence et thèmes","Darstellung und Designs","Aspetto e temi","外観とテーマ","外观和主题"});
        WORDS.put("Sugestões de pesquisa",new String[]{"Search suggestions","Sugerencias de búsqueda","Suggestions de recherche","Suchvorschläge","Suggerimenti di ricerca","検索候補","搜索建议"});
        WORDS.put("Pesquisar por imagem",new String[]{"Search by image","Buscar por imagen","Recherche par image","Bildersuche","Ricerca per immagine","画像で検索","以图搜图"});
        WORDS.put("TEK Shields",new String[]{"TEK Shields","TEK Shields","TEK Shields","TEK Shields","TEK Shields","TEK Shields","TEK Shields"});
        WORDS.put("Conexões de download",new String[]{"Download connections","Conexiones de descarga","Connexions de téléchargement","Download-Verbindungen","Connessioni di download","ダウンロード接続数","下载连接数"});
        WORDS.put("Compartilhar página",new String[]{"Share page","Compartir página","Partager la page","Seite teilen","Condividi pagina","ページを共有","分享网页"});
        WORDS.put("Fechar aba atual",new String[]{"Close current tab","Cerrar pestaña actual","Fermer l'onglet actuel","Aktuellen Tab schließen","Chiudi scheda attuale","現在のタブを閉じる","关闭当前标签页"});
        WORDS.put("Sobre o TEK BROWSER",new String[]{"About TEK BROWSER","Acerca de TEK BROWSER","À propos de TEK BROWSER","Über TEK BROWSER","Informazioni su TEK BROWSER","TEK BROWSERについて","关于 TEK BROWSER"});
        WORDS.put("NAVEGAÇÃO",new String[]{"NAVIGATION","NAVEGACIÓN","NAVIGATION","NAVIGATION","NAVIGAZIONE","ナビゲーション","导航"});
        WORDS.put("BIBLIOTECA",new String[]{"LIBRARY","BIBLIOTECA","BIBLIOTHÈQUE","BIBLIOTHEK","LIBRERIA","ライブラリ","资料库"});
        WORDS.put("PERSONALIZAÇÃO",new String[]{"PERSONALIZATION","PERSONALIZACIÓN","PERSONNALISATION","PERSONALISIERUNG","PERSONALIZZAZIONE","カスタマイズ","个性化"});
        WORDS.put("PROTEÇÃO E AJUSTES",new String[]{"PROTECTION & SETTINGS","PROTECCIÓN Y AJUSTES","PROTECTION ET RÉGLAGES","SCHUTZ & EINSTELLUNGEN","PROTEZIONE E IMPOSTAZIONI","保護と設定","保护与设置"});
        WORDS.put("PÁGINA",new String[]{"PAGE","PÁGINA","PAGE","SEITE","PAGINA","ページ","网页"});
        WORDS.put("Escolher arquivo",new String[]{"Choose file","Elegir archivo","Choisir un fichier","Datei wählen","Scegli file","ファイルを選択","选择文件"});
        WORDS.put("Compatibilidade",new String[]{"Compatibility","Compatibilidad","Compatibilité","Kompatibilität","Compatibilità","互換性","兼容性"});
        WORDS.put("Cancelar",new String[]{"Cancel","Cancelar","Annuler","Abbrechen","Annulla","キャンセル","取消"});
        WORDS.put("Pesquisar",new String[]{"Search","Buscar","Rechercher","Suchen","Cerca","検索","搜索"});
        WORDS.put("TEK PRIVATE",new String[]{"TEK PRIVATE","TEK PRIVATE","TEK PRIVATE","TEK PRIVATE","TEK PRIVATE","TEK PRIVATE","TEK PRIVATE"});
        WORDS.put("Pesquisar ou falar",new String[]{"Search or speak","Buscar o hablar","Rechercher ou parler","Suchen oder sprechen","Cerca o parla","検索または音声入力","搜索或语音输入"});
    }
    private TekLocale(){}
    public static int index(Context c){return Math.max(0,Math.min(NAMES.length-1,c.getSharedPreferences("tek_settings",Context.MODE_PRIVATE).getInt("tek_language",0)));}
    public static void set(Context c,int index){if(index>=0&&index<NAMES.length)c.getSharedPreferences("tek_settings",Context.MODE_PRIVATE).edit().putInt("tek_language",index).apply();}
    public static String code(Context c){return CODES[index(c)];}
    public static String speech(Context c){return SPEECH[index(c)];}
    public static String tr(Context c,String original){String[] values=WORDS.get(original);int i=index(c);return i==0||values==null?original:values[i-1];}
}
