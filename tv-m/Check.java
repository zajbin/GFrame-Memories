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
 System.out.println("PASS: kids alias+lock,  eviction, duplicate, restart, 300 offline picks, dates, album switch, forget, stale writes");
 }}
