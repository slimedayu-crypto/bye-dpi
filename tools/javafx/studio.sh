#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/../.."
: "${FX_LIB:?Set FX_LIB to the OpenJFX and Monocle jar directory}"
mkdir -p build/art
javac -encoding UTF-8 -cp "$FX_LIB/*" -d build/art src/main/java/dev/luma/Track.java tools/javafx/*.java
options=(-Xmx1400m -Dprism.order=sw)
if [[ "${1:-}" == --export ]]; then
    options+=(-Dglass.platform=Monocle -Dmonocle.platform=Headless -Djava.awt.headless=true)
fi
java "${options[@]}" -cp "build/art:$FX_LIB/*" dev.luma.Launch "$@"
