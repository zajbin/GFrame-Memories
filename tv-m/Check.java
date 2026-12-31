package io.github.terry.gframetv.m;
import java.io.*;import java.nio.file.*;import java.util.*;
class Check{
 static Disk.Shot sample(int n)throws Exception{
 byte[] data=new byte[4096];Arrays.fill(data,(byte)n);
 return new Disk.Shot(new Album.Item("id"+n,"url"+n,"day"+n),new PhotoData(new ByteArrayInputStream(data),data.length),true);
 }
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
 File root=Files.createTempDirectory("frames").toFile();
 Disk d=new Disk(root,"a");ok(d.find(null,"")==null);
 d.save(sample(1));ok(d.find(null,"url1")==null);
 for(int n=2;n<=50;n++){d.save(sample(n));ok(d.files().length==Math.min(n,10));}
 d=new Disk(root,"a");
 for(int n=1;n<=50;n++)ok((d.find("url"+n,"")!=null)==(n>40));
 String last="";
 for(int i=0;i<300;i++){
 Disk.Shot s=d.find(null,last);ok(!s.fresh&&!s.item.url.equals(last));last=s.item.url;
 ok(s.item.day.equals("day"+s.bytes.data[0]));}
 d.save(sample(47));ok(d.files().length==10);
 Disk next=new Disk(root,"b");ok(next.files().length==0);
 d.save(sample(8));ok(next.files().length==0);
 next.save(sample(4));Disk.clear(root);next.save(sample(9));ok(next.files().length==0);
 ok(Kids.aliasMatch("com.google.android.youtube.tv","com.google.android.youtube.tvkids"));
 ok(Kids.aliasMatch("com.google.android.youtube.tv","app.tizentube"));
 ok(Kids.aliasMatch("com.netflix.ninja","com.google.android.youtube.tv")==false);
 // Kids lock decision (audit 2026-12-30): always-limited locks
 // with no grant; a same-day paused grant opens; a paused grant
 // from a previous day is expired and locks again; master OFF
 // and no-limit open; expired-today grant relocks a daily limit.
 ok(Kids.blockedDecision(true,-1,0,1000,0,"","20261230",0));
 ok(!Kids.blockedDecision(true,-1,35000,1000,0,"","20261230",0));
 ok(Kids.pausedValid(35000,"20261230","20261230"));
 ok(!Kids.pausedValid(35000,"20261229","20261230"));
 ok(!Kids.blockedDecision(false,-1,0,1000,0,"","20261230",0));
 ok(!Kids.blockedDecision(true,0,0,1000,0,"","20261230",99999));
 ok(!Kids.blockedDecision(true,-1,0,1000,2000,"20261230","20261230",0));
 ok(Kids.blockedDecision(true,30,0,3000,2000,"20261230","20261230",0));
 ok(!Kids.blockedDecision(true,30,0,3000,2000,"20261229","20261230",0));
 // Default-always (Terry 2026-12-30): absent key + PIN +
 // launchable = ALWAYS (new apps covered); explicit manual
 // unlimited/daily preserved; no PIN yet = no default;
 // exempt and non-launchable packages never default-lock.
 ok(Kids.limitDecision(false,true,false,0,true)==Kids.ALWAYS);
 ok(Kids.limitDecision(false,true,true,0,true)==0);
 ok(Kids.limitDecision(false,true,true,30,true)==30);
 ok(Kids.limitDecision(false,false,false,0,true)==0);
 ok(Kids.limitDecision(true,true,false,0,true)==0);
 ok(Kids.limitDecision(false,true,false,0,false)==0);
 // English repeat playback: sentence queue rebuilds identically
 // on every Nghe lại press (unlimited, no consumption state).
 ok(KidsBlock.splitSentences("Hello world. How are you?")
  .equals(java.util.Arrays.asList("Hello world.","How are you?")));
 ok(KidsBlock.splitSentences("apple").size()==1);
 ok(KidsBlock.splitSentences("  ").isEmpty());
 // Listening start delay (Terry 2026-12-31): first sound
 // waits 1s so the start is not clipped.
 ok(KidsBlock.ENG_AUDIO_START_DELAY_MS==1000);
 // Wake home-first decision (Terry 2026-12-31): inside the
 // armed boot/wake window launch over stock/app/unknown;
 // rollback (disabled), expired window, OTA, own package and
 // installer never launch.
 ok(WakeHome.decision(true,1000,91000,"com.mitv.tvhome","own",false));
 ok(WakeHome.decision(true,1000,91000,"","own",false));
 ok(WakeHome.decision(true,1000,91000,"com.netflix.ninja","own",false));
 ok(!WakeHome.decision(false,1000,91000,"com.mitv.tvhome","own",false));
 ok(!WakeHome.decision(true,92000,91000,"com.mitv.tvhome","own",false));
 ok(!WakeHome.decision(true,1000,91000,"com.mitv.tvhome","own",true));
 ok(!WakeHome.decision(true,1000,91000,"own","own",false));
 ok(!WakeHome.decision(true,1000,91000,
   "com.android.packageinstaller","own",false));
 // TV settings entry (Terry 2026-12-31): User Manual/help pages
 // never rank as settings; real entry/main pages still do.
 ok(Main.settingsActRank(
   "com.xiaomi.mitv.settings.UserManualActivity")==99);
 ok(Main.settingsActRank(
   "com.xiaomi.mitv.settings.help.HelpActivity")==99);
 ok(Main.isManualHelpName("User Manual"));
 ok(Main.isManualHelpName("使用说明书"));
 ok(Main.settingsActRank(
   "com.xiaomi.mitv.settings.entry.MainActivity")==0);
 ok(Main.settingsActRank(
   "com.android.tv.settings.MainSettingsActivity")==1);
 // Adaptive AI quiz (Terry 2026-12-31): streak raises
 // target faster, wrong eases it, bounds clamp, subjects
 // allowlisted, diagnosis/score claims banned.
 ok(AiQuiz.adapt(10,true,0)>10);
 ok(AiQuiz.adapt(10,true,4)>AiQuiz.adapt(10,true,0));
 ok(AiQuiz.adapt(10,false,0)<10);
 ok(AiQuiz.adapt(18,true,4)==18&&AiQuiz.adapt(4,false,0)==4);
 ok(AiQuiz.subjectOk("IQ")&&AiQuiz.subjectOk("EQ"));
 ok(!AiQuiz.subjectOk("Toán"));
 ok(AiQuiz.banned("Chẩn đoán điểm IQ của bé"));
 ok(!AiQuiz.banned("Dãy số tiếp theo là gì?"));
 ok(AiQuiz.questionsUrl("https://x.workers.dev/")
  .equals("https://x.workers.dev/questions"));
 ok(AiQuiz.questionsUrl("https://x.workers.dev/questions")
  .equals("https://x.workers.dev/questions"));
 ok(AiQuiz.pairValueOk("https://x.workers.dev\t1234567890abcdef"));
 ok(!AiQuiz.pairValueOk("http://x.workers.dev\t1234567890abcdef"));
 ok(!AiQuiz.pairValueOk("https://x.workers.dev\tshort"));
 // AI setup QR 1 must open Terry's exact GitHub worker.js page.
 ok(Main.AI_WORKER_CODE_URL.equals(
  "https://github.com/zajbin/GFrame-Memories/blob/main/iqeq-data/ai-proxy/worker.js"));
 // AI badge flag: ai-* concept identities are AI, bank
 // concepts are not (snapshot round-trip keeps the flag).
 ok(KidsQuiz.aiFromId("IQ|ai-test-1"));
 ok(!KidsQuiz.aiFromId("EQ|eq:share"));
 ok(!KidsQuiz.aiFromId(""));
 // Quiz history rules (Terry 2026-12-31): stop at 5 wrong,
 // wrong repeats due after exactly 20 more answered questions,
 // math identity canonicalises commutative operands.
 ok(KidsQuiz.WRONG_LIMIT==5&&KidsQuiz.REPEAT_AFTER==20);
 ok(KidsQuiz.dueAfterAnswered(0)==20);
 ok(KidsQuiz.dueAfterAnswered(137)==157);
 KidsQuiz.Q mq=new KidsQuiz.Q("Toán","4 × 3 = ?",
  new String[]{"12","7","9","14"},0);
 ok(KidsQuiz.identity(mq).equals("Toán|3 × 4 = ?"));
 KidsQuiz.Q eq1=new KidsQuiz.Q("Tiếng Anh","\"cat\" nghĩa là gì?",
  new String[]{"con mèo","con chó","con chim","con cá"},0);
 eq1.english=true;eq1.kind="choice";
 KidsQuiz.Q eq2=new KidsQuiz.Q("Tiếng Anh","\"con mèo\" trong tiếng Anh là gì?",
  new String[]{"cat","dog","bird","fish"},0);
 eq2.english=true;eq2.kind="choice";
 ok(!KidsQuiz.identity(eq1).equals(KidsQuiz.identity(eq2)));
 // Gamification: tiers, rewards, Lucky Star payout, rolls.
 ok(KidsQuiz.reward(0)==1&&KidsQuiz.reward(1)==2
  &&KidsQuiz.reward(2)==3);
 ok(KidsQuiz.optionCount(0)==4&&KidsQuiz.optionCount(1)==5
  &&KidsQuiz.optionCount(2)==6);
 ok(KidsQuiz.payout(0,true,true)==2&&KidsQuiz.payout(0,false,true)==-1);
 ok(KidsQuiz.payout(1,true,true)==4&&KidsQuiz.payout(1,false,true)==-2);
 ok(KidsQuiz.payout(2,true,true)==6&&KidsQuiz.payout(2,false,true)==-3);
 ok(KidsQuiz.payout(1,true,false)==2&&KidsQuiz.payout(2,false,false)==0);
 // Lucky Star supply: fresh app-process start grants 1;
 // reopening in same process does not refill a spent star;
 // only a run ending at 5 wrong regains exactly one use;
 // never stacks; voluntary stop grants none.
 ok(KidsQuiz.clampStars(-1)==0&&KidsQuiz.clampStars(9)==1);
 ok(KidsQuiz.starsAtProcessStart(0,true)==1);
 ok(KidsQuiz.starsAtProcessStart(1,true)==1);
 ok(KidsQuiz.starsAtProcessStart(0,false)==0);
 ok(KidsQuiz.starsAtProcessStart(1,false)==1);
 ok(KidsQuiz.starsAfterRunEnd(0,true)==1);
 ok(KidsQuiz.starsAfterRunEnd(0,false)==0);
 ok(KidsQuiz.starsAfterRunEnd(1,false)==1);
 ok(KidsQuiz.starsAfterRunEnd(1,true)==1);
 int reds=0,yellows=0;
 for(int i=0;i<27;i++){int t=KidsQuiz.tierForRoll(i);
  if(t==2)reds++;else if(t==1)yellows++;}
 ok(reds==1&&yellows==3);
 KidsQuiz.Q nq=new KidsQuiz.Q("Toán","6 × 7 = ?",
  new String[]{"42","36","40","48"},0);
 ok(KidsQuiz.expandOptions(nq,2)&&nq.opts.length==6
  &&nq.opts[nq.ok].equals("42")&&nq.tier==2);
 java.util.Set<String> uniq=new java.util.HashSet<>(
  java.util.Arrays.asList(nq.opts));
 ok(uniq.size()==6);
 // Long order sentence chips pack whole words into rows:
 // widths that overflow one row wrap to a second row, and a
 // single over-wide chip stays whole on its own row.
 ok(KidsBlock.packRows(new int[]{120,90,140,80,110,95},632,10)
  .size()==2);
 ok(KidsBlock.packRows(new int[]{80,90,70},632,10).size()==1);
 ok(KidsBlock.packRows(new int[]{700,80},632,10).size()==2);
 // Balanced question wrap: "Câu 3: Tiết kiệm tiền có ích gì?"
 // must not drop the last short word alone onto line two.
 java.util.List<Integer> bb=KidsBlock.balancedBreaks(
  new int[]{70,30,55,60,55,35,35,40},504,8);
 ok(bb.size()<=1);
 // Forced two lines: break balances, last line has >1 word.
 java.util.List<Integer> bb2=KidsBlock.balancedBreaks(
  new int[]{90,90,90,90,90,30},300,8);
 ok(bb2.size()==1&&bb2.get(0)<5);
 ok(KidsBlock.balancedBreaks(new int[]{50,50},300,8).isEmpty());
 System.out.println("PASS: kids alias+lock,  eviction, duplicate, restart, 300 offline picks, dates, album switch, forget, stale writes");
 }}
