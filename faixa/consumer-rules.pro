# :faixa. A parte nativa (faixa_jni.cpp) acha estes nomes pelo texto: manter se o app encolher o código.
-keep class dev.gattiboni.mobiledj.faixa.Nativo { native <methods>; }
-keep interface dev.gattiboni.mobiledj.faixa.Nativo$Aviso { *; }
-keep class * implements dev.gattiboni.mobiledj.faixa.Nativo$Aviso { boolean continuar(float); }
