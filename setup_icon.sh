#!/bin/bash
set -e

echo "=== Установка иконки приложения ==="

# 1. Ищем загруженную картинку
ICON_SRC=""
if [ -f "icon.png" ]; then
    ICON_SRC="icon.png"
elif [ -f "ic_launcher_foreground.png" ]; then
    ICON_SRC="ic_launcher_foreground.png"
else
    # Ищем первый попавшийся png файл в корне репозитория
    ICON_SRC=$(find . -maxdepth 1 -iname "*.png" | head -n 1)
fi

if [ -z "$ICON_SRC" ]; then
    echo "ОШИБКА: Файл картинки (.png) не найден в корне репозитория!"
    echo "Загрузите вашу картинку в корень репозитория (рядом с папкой app) и назовите её icon.png"
    exit 1
fi

echo "Найдена картинка: $ICON_SRC"

# 2. Создаем нужные директории ресурсов
mkdir -p app/src/main/res/drawable-nodpi
mkdir -p app/src/main/res/mipmap-anydpi-v26
mkdir -p app/src/main/res/values

# 3. Копируем иконку в drawable-nodpi (и удаляем исходник из корня, если это icon.png)
cp "$ICON_SRC" app/src/main/res/drawable-nodpi/ic_launcher_foreground.png
if [ "$ICON_SRC" = "icon.png" ] || [ "$ICON_SRC" = "./icon.png" ]; then
    rm "$ICON_SRC"
fi

# 4. Создаем файл цвета фона (темно-зеленый в тон иконке)
cat << 'EOF' > app/src/main/res/values/ic_launcher_background.xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#0C5320</color>
</resources>
EOF

# 5. Создаем XML для обычной и круглой адаптивной иконки (Android 8+)
cat << 'EOF' > app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background"/>
    <foreground android:drawable="@drawable/ic_launcher_foreground"/>
</adaptive-icon>
EOF

cp app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml

# 6. Обновляем старые растровые иконки (если папки mipmap-* существуют) для Android 7 и ниже
for dir in app/src/main/res/mipmap-mdpi app/src/main/res/mipmap-hdpi app/src/main/res/mipmap-xhdpi app/src/main/res/mipmap-xxhdpi app/src/main/res/mipmap-xxxhdpi; do
    if [ -d "$dir" ]; then
        cp app/src/main/res/drawable-nodpi/ic_launcher_foreground.png "$dir/ic_launcher.png"
        cp app/src/main/res/drawable-nodpi/ic_launcher_foreground.png "$dir/ic_launcher_round.png"
    fi
done

# 7. Проверяем AndroidManifest.xml
MANIFEST="app/src/main/AndroidManifest.xml"
if [ -f "$MANIFEST" ]; then
    if ! grep -q 'android:icon=' "$MANIFEST"; then
        sed -i 's/<application/<application android:icon="@mipmap\/ic_launcher" android:roundIcon="@mipmap\/ic_launcher_round"/' "$MANIFEST"
    fi
fi

echo "=== Готово! Все файлы иконки успешно настроены. ==="
