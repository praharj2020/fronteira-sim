# Mantém os nomes dos componentes declarados no manifest (o R8 já o faz, isto é só por segurança)
-keep class pt.fronteira.app.monitor.** extends android.content.BroadcastReceiver { *; }
-keep class pt.fronteira.app.update.InstallReceiver { *; }
