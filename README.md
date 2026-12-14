# FinalBoss

بلوكن زعيم بثلاث أطوار لسيرفر **Paper 1.21.11** (مو Spigot)، يحتاج Java 21.

## التركيب
1. ابني الملف: `mvn package` أو من تبويب Actions بـ GitHub.
2. حط `FinalBoss.jar` بمجلد `plugins` وأعد تشغيل السيرفر.
3. صعوبة العالم لازم مو Peaceful.

## الأوامر (للـ OP) : `/pss` أو `/poss`
| الأمر | شيسوي |
|---|---|
| `/pss setcreate <name>` | يبني الغرفة كدامك، وأنت واكف بمكان الباب |
| `/pss delete <name>` | يمسح الغرفة ويرجع المكان |
| `/pss respawnposs <name>` | يخلي مكان البوس بمكانك |
| `/pss natural <name> ice,black` | يغير البلوكات والزجاج |
| `/pss design <name> temple` | يغير الديزاين بس |
| `/pss fight <name>` | تايتل، وبعد 10 ثواني يبدي القتال |
| `/pss spawn <name>` | يرسبن البوس فوراً |
| `/pss sendtitle <name>` | يرسل التايتل بس |
| `/pss skip` | يسكب أنميشن الموت |
| `/pss list` | الغرف والألوان والديزاينات |

## الديزاينات
gothic, temple, crystal, rings, ruins, arches, chaos, royal

## الألوان
shadow, ice, black, nether, blood, end, ocean, gold, nature, white, amethyst, copper, deepslate, cherry

## التوقيت
- البوس يكوم كل 7 أيام حقيقية وينفتح الزجاج.
- بعد ما يموت يرجع بعد 24 ساعة نايم على سيفه.

## الجوائز واللعنة
اللي يضرب آخر ضربة ياخذ السيف والدروع، وتصيبه **THE BLACK CURSE** لحد ما يموت.

## الإعدادات (`config.yml`)
قلوب كل طور، الضرر، الحجم، الضربة القاضية، التوقيت، وإرجاع الأغراض المخفية.
