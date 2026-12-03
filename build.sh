#!/usr/bin/env bash
# Сборка без Maven/Gradle: компиляция, тесты, упаковка dist/laba6.jar.
set -euo pipefail
cd "$(dirname "$0")"

OUT=out/build
mkdir -p "$OUT/main" "$OUT/test" dist
find "$OUT" -name '*.class' -type f -delete

echo "[1/3] Компиляция"
javac --release 17 -encoding UTF-8 -Xlint:all -d "$OUT/main" $(find src -name '*.java')

echo "[2/3] Тесты"
javac --release 17 -encoding UTF-8 -cp "$OUT/main" -d "$OUT/test" $(find test -name '*.java')
java -Xmx2g -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT/main:$OUT/test" soccer.Tests

echo "[3/3] Упаковка dist/laba6.jar"
jar --create --file dist/laba6.jar --main-class soccer.Main -C "$OUT/main" .
echo "Готово: dist/laba6.jar"
echo "Запуск:  java -Xmx2g -jar dist/laba6.jar          (полный эксперимент, отчёт results/RESULTS.md)"
echo "         java -Xmx2g -jar dist/laba6.jar --gui    (графическое окно)"
