# Widget da tela inicial (além das regras geradas pelo aapt via AndroidManifest.xml).
-keep class io.github.walterfr.jotmd.widget.JotNoteWidgetProvider { *; }
-keep class io.github.walterfr.jotmd.widget.JotWidgetRemoteViewsService { *; }

# Anotações compile-only de dependências JVM (ex.: org.jetbrains:markdown).
-dontwarn org.jetbrains.annotations.**
