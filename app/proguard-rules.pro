# Правила R8 для release-сборки.
#
# Библиотеки проекта (kotlinx.serialization, Retrofit, OkHttp, Hilt, Room, Navigation, Coil,
# Vico) приносят свои правила сами, поэтому здесь только то, чего в них нет. Добавляй правило,
# только когда release-сборка падает или теряет что-то в рантайме, и пиши рядом, что именно.

# Номера строк в стектрейсах крашей; имя исходного файла при этом скрыто.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Glance хранит на диске имя класса виджета и по нему ищет поставленные виджеты (getGlanceIds). R8 переименовывает
# BlStatsWidget и CompareWidget в каждой сборке по-своему, и после обновления приложения виджеты не находятся:
# список id пуст, виджет не обновляется. Имена классов виджетов оставляем как есть.
-keepnames class * extends androidx.glance.appwidget.GlanceAppWidget
