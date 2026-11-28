// Корневой файл сборки. Версии плагинов описаны в gradle/libs.versions.toml,
// поэтому здесь достаточно объявить плагин, не подключая его:
plugins {
    alias(libs.plugins.android.application) apply false
}
