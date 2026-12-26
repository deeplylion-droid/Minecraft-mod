say "done"
grep -aiE "exception|error|WARN" $LA $LB $LS $(ls $LC 2>/dev/null) | grep -v "JAVA_TOOL\|Exception in thread \"Thread-\|DEBUG\|minecraftservices\|Services are unavailable\|UnknownHost\|ALSA\|OpenAL\|SoundSystem\|No key layers\|OFFLINE\|offline\|insecure\|hackers\|usernames" | cut -c1-260 | sort | uniq -c | sort -rn | head -40
kill $CA $CB $CC 2>/dev/null; sleep 4
con "stop"; sleep 8
kill $SPID $KEEP $X1 $X2 $X3 2>/dev/null
cp $A/screenshots/*.png $B/screenshots/*.png $C/screenshots/*.png $OUT/ 2>/dev/null
echo "screenshots: $(ls $OUT/*.png 2>/dev/null | wc -l) in $OUT"
rm -f $D/driver.pid
