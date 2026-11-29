#!/bin/sh
# Збирає BRIEF.md: інструкція для інших нейронок + GAME_DESIGN.md + ROADMAP.md в одному файлі.
# Запуск: sh make_brief.sh [номер_кола]   (з папки android/docs; default 4)
cd "$(dirname "$0")" || exit 1
ROUND="${1:-4}"
{
cat brief_header.md
echo; echo "---"; echo; echo "# PART 1. DESIGN DOCUMENT"; echo
cat GAME_DESIGN.md
echo; echo "---"; echo; echo "# PART 2. ROADMAP"; echo
cat ROADMAP.md
echo; echo "---"; echo; echo "# PART 3. OPEN QUESTIONS"; echo
cat OPEN_QUESTIONS.md
echo; echo "---"; echo
cat brief_footer.md
} | sed "s/__ROUND__/$ROUND/g" > BRIEF.md
echo "BRIEF.md готовий ($(wc -c < BRIEF.md) байт)"
