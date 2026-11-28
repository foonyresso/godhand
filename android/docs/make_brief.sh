#!/bin/sh
# Збирає BRIEF.md: інструкція для інших нейронок + GAME_DESIGN.md + ROADMAP.md в одному файлі.
# Запуск: sh make_brief.sh   (з папки android/docs)
cd "$(dirname "$0")" || exit 1
{
cat brief_header.md
echo; echo "---"; echo; echo "# ЧАСТИНА 1. ДИЗАЙН-ДОКУМЕНТ"; echo
cat GAME_DESIGN.md
echo; echo "---"; echo; echo "# ЧАСТИНА 2. ПЛАН ЕТАПІВ"; echo
cat ROADMAP.md
echo; echo "---"; echo
cat brief_footer.md
} > BRIEF.md
echo "BRIEF.md готовий ($(wc -c < BRIEF.md) байт)"
