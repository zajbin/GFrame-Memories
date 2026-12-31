package io.github.terry.gframetv.m;
import java.util.*;
import android.content.Context;
import android.content.SharedPreferences;
// Offline quiz run for self-extension (Terry 2026-12-29 18:01):
// no difficulty choice. Questions start one year above the
// child's age (age 10 -> age-11 level), English is exactly
// 40% of a run (8 of every 20 questions) on its own CEFR
// curriculum (KidsEnglish), each correct answer
// earns +1 minute accumulated in the run, and difficulty
// steps up after every correct answer, in half-year finer steps. The child may stop
// any time and watch with the minutes earned; 5 wrong answers
// end the run keeping the minutes earned. No question limit.
// No network: math is generated procedurally by age band, the
// other subjects draw from a built-in bank tagged by minimum
// age. Four options, shuffled.
// Question history (Terry 2026-12-31): a CORRECT question
// never repeats. A WRONG question is stored as an exact
// snapshot in a persistent queue and returns after 20 more
// answered questions (all subjects/runs/sessions count;
// the repeat is the next question once those 20 are done),
// then keeps returning every 20 answered questions until
// answered correctly. Due repeats take precedence over the
// normal subject proportions. Legacy used sets from older
// versions are treated as already-correct/blocked (their
// outcome is unknown) until an admin reset. No bank cycle
// reset: an exhausted subject falls back to another subject
// or newly generated math rather than repeating a correct
// question. English exact exercises follow the same rule;
// a different exercise type for the same word is a different
// question, but words in the wrong queue are held out of new
// English questions until the exact repeat is resolved.
final class KidsQuiz{
 static final int WRONG_LIMIT=5;
 static final int REPEAT_AFTER=20;
 static long dueAfterAnswered(long seq){return seq+REPEAT_AFTER;}
 static int reward(int tier){return tier+1;}
 static int optionCount(int tier){return 4+tier;}
 // Lucky Star payout: bet doubles the reward when correct,
 // subtracts half the base reward when wrong (white +2/-1,
 // yellow +4/-2, red +6/-3). No bet: +reward / 0.
 static int payout(int tier,boolean correct,boolean bet){
  if(correct)return reward(tier)*(bet?2:1);
  return bet?-reward(tier):0;}
 // Lucky Star supply (Terry 2026-12-31 corrections): one
 // star is available when a fresh app process first reaches
 // Home or the quiz (normally TV boot / first app open), and
 // after it is spent it is regained only when a run ends by
 // reaching 5 wrong. No earn-by-correct; voluntary stop
 // grants none. At most one star/use is ever stored: every
 // grant replenishes it to 1, never stacks. The static flag
 // below lives only for this Android process, so reopening
 // Settings or the quiz in the same process cannot refill a
 // spent star; process death / TV reboot resets it.
 static final int STAR_MAX=1;
 static int clampStars(int n){return Math.max(0,Math.min(STAR_MAX,n));}
 static int starsAtProcessStart(int stars,boolean firstStart){
  return firstStart?STAR_MAX:clampStars(stars);}
 static int starsAfterRunEnd(int stars,boolean endedByFiveWrong){
  return clampStars(stars+(endedByFiveWrong?1:0));}
 private static volatile boolean starProcessStartDone;
 static synchronized int ensureStarAtProcessStart(Context c){
  SharedPreferences p=Kids.p(c);
  int stars=clampStars(p.getInt("kids_quiz_stars_v2",0));
  if(starProcessStartDone)return stars;
  starProcessStartDone=true;
  stars=starsAtProcessStart(stars,true);
  p.edit().putInt("kids_quiz_stars_v2",stars).commit();
  return stars;}
 static int tierForRoll(int roll){ // roll 0..26
  return roll==0?2:roll<=3?1:0;}
 static int rollTier(Context c,int asked){
  if(asked<4)return 0;
  long last=Kids.p(c).getLong("kids_quiz_last_special",-100);
  if(answeredSeq(c)-last<5)return 0;
  return tierForRoll(R.nextInt(27));}
 static void noteTier(Context c,int tier){
  if(tier>0)Kids.p(c).edit().putLong(
   "kids_quiz_last_special",answeredSeq(c)).commit();}
 // Grow a 4-option choice question to 5/6 options with
 // plausible extra distractors: nearby numbers for numeric
 // answers, same-subject bank wrong options otherwise
 // (script-matched so English words get English words and
 // Vietnamese meanings get Vietnamese meanings), VOCAB pools
 // for English. Returns false when no safe extra exists.
 static boolean asciiOnly(String t){
  for(int i=0;i<t.length();i++)if(t.charAt(i)>127)return false;
  return true;}
 static boolean expandOptions(Q q,int tier){
  if(tier<=0)return true;
  if(!"choice".equals(q.kind)&&!"listen".equals(q.kind))
   return false;
  int want=optionCount(tier);
  List<String> opts=new ArrayList<>(Arrays.asList(q.opts));
  Set<String> seen=new HashSet<>();
  for(String o:opts)seen.add(o.toLowerCase());
  String ans=q.opts[q.ok];
  List<String> cand=new ArrayList<>();
  try{
   long v=Long.parseLong(ans.replace(".","").replace(",",""));
   for(long d:new long[]{1,-1,2,-2,10,-10,3,-3,5,-5,20,-20})
    if(v+d>=0)cand.add(String.valueOf(v+d));
  }catch(Exception ignored){}
  if(q.english){
   boolean en=asciiOnly(ans);
   for(String pair:VOCAB){String[] kv=pair.split("\\|",2);
    cand.add(en?kv[0]:kv[1]);}
  }
  try{
   for(String[] e:bankOf(q.subject)){
    for(int j=2;j<e.length&&j<=5;j++)cand.add(e[j]);
    if(e.length>8){cand.add(e[8]);}
    if(e.length>9){cand.add(e[9]);}}
  }catch(Exception ignored){}
  Collections.shuffle(cand,R);
  boolean ansAscii=asciiOnly(ans);
  for(String candOpt:cand){
   if(opts.size()>=want)break;
   if(candOpt==null||candOpt.isEmpty()||candOpt.length()>160)
    continue;
   if(asciiOnly(candOpt)!=ansAscii)continue;
   if(seen.add(candOpt.toLowerCase()))opts.add(candOpt);}
  if(opts.size()<want)return false;
  String[] arr=opts.toArray(new String[0]);
  q.ok=shuffle(arr);
  if(!ans.equals(arr[q.ok]))q.ok=Arrays.asList(arr).indexOf(ans);
  // shuffle() tracks index 0; rebuild ok by value to be safe.
  q.ok=Arrays.asList(arr).indexOf(ans);
  q.opts=arr;q.tier=tier;
  return true;}
 static final class Q{
  final String subject,text;String[] opts;int ok;final int level,minutes;
  // English curriculum extras (KidsEnglish); defaults keep
  // every other subject a plain 4-choice question.
  String kind="choice",label="",speak="",explain="",answerText="",why="",id="";
  boolean repeat=false;
  boolean ai=false; // AI-generated (badge shown)
  int tier=0; //0 white +1m, 1 yellow +2m, 2 red +3m
  String[] concepts,matchWords;int[] matchOk;int unitIdx=-1;
  boolean english=false;
  Q(String s,String t,String[] o,int ok){this(s,t,o,ok,1,10);}
  Q(String s,String t,String[] o,int ok,int level,int minutes){
   subject=s;text=t;opts=o;this.ok=ok;this.level=level;this.minutes=minutes;}
 }
 static final Random R=new SecureRandomCompat();
 // SecureRandom via java.security would also do; plain Random
 // seeded from nanoTime is fine for question order.
 static final class SecureRandomCompat extends Random{
  SecureRandomCompat(){super(System.nanoTime()^0x9e3779b97f4a7c15L);}
 }
 // Run question: difficulty rises after EVERY correct answer
 // (Terry 2026-12-29 18:16) in finer half-year steps: target
 // level = child age + 1 + correct/2.0, so each correct answer
 // moves the target half a year (bank picks nearest that level,
 // math operand ranges also grow a little each correct answer)
 // instead of a whole year every 2 correct. Slots in every
 // 20 questions (asked is 0-based): English 8 = 40% (questions
 // 2, 4, 6, 8, 12, 14, 16, 18; Terry 2026-12-30, up from
 // 30%), natural/social science 1 = 5% (question 1), football
 // 1 = 5% (question 11), IQ 1 = 5% (question 10), EQ 1 = 5%
 // (question 20); the other 40% spread over
 // math/history/physics/biology/
 // Vietnamese, geography, technology, life skills, safety,
 // environment, arts, sports and logic. Each correct answer
 // is worth +1 minute.
 static String lastText="";static String lastConcept="";
 static String concept(String[] e){
  return e.length>6&&e[6]!=null&&!e[6].isEmpty()?e[6]:e[1];}
 // Legacy persistent used-question store, one set per subject.
 static String usedKey(String subj){
  return "kids_quiz_used_"+subj.hashCode();}
 static Set<String> used(Context c,String subj){
  Set<String> u=Kids.p(c).getStringSet(usedKey(subj),null);
  return u==null?new HashSet<String>():new HashSet<>(u);}
 static final String[] ALL_SUBJECTS={"Toán","Lịch sử","Vật lý",
  "Sinh học","Tiếng Việt","Địa lý","Công nghệ","Kỹ năng sống",
  "An toàn","Môi trường","Nghệ thuật","Thể thao","Tư duy logic",
  "Khoa học tự nhiên xã hội","Bóng đá","IQ","EQ"};
 // ---- Correct / wrong-repeat history (2026-12-31) ----
 static long answeredSeq(Context c){
  return Kids.p(c).getLong("kids_quiz_seq_v2",0);}
 static Set<String> correctIds(Context c){
  Set<String> u=Kids.p(c).getStringSet("kids_quiz_correct_v2",null);
  return u==null?new HashSet<String>():new HashSet<>(u);}
 static List<org.json.JSONObject> wrongQueue(Context c){
  List<org.json.JSONObject> out=new ArrayList<>();
  try{
   org.json.JSONArray a=new org.json.JSONArray(
    Kids.p(c).getString("kids_quiz_wrong_v2","[]"));
   for(int i=0;i<a.length();i++)out.add(a.getJSONObject(i));
  }catch(Exception ignored){}
  out.sort((a,b)->{
   int d=Long.compare(a.optLong("due",0),b.optLong("due",0));
   return d!=0?d:Long.compare(a.optLong("order",0),b.optLong("order",0));});
  return out;}
 static String queuedCacheKey=null;
 static Set<String> queuedCache=new HashSet<>();
 static Set<String> queuedIds(Context c){
  String raw=Kids.p(c).getString("kids_quiz_wrong_v2","[]");
  if(raw.equals(queuedCacheKey))return new HashSet<>(queuedCache);
  Set<String> out=new HashSet<>();
  for(org.json.JSONObject e:wrongQueue(c))out.add(e.optString("id",""));
  queuedCacheKey=raw;queuedCache=new HashSet<>(out);
  return out;}
 static Set<String> queuedEnglishConcepts(Context c){
  Set<String> out=new HashSet<>();
  for(org.json.JSONObject e:wrongQueue(c)){
   Q q=qFromJson(e.optJSONObject("q"));
   if(q!=null&&q.english&&q.concepts!=null)
    out.addAll(Arrays.asList(q.concepts));}
  return out;}
 // Concept ids blocked for a subject (legacy + correct +
 // queued), for AI generation avoidance / unused counts.
 static Set<String> blockedIds(Context c,String subj){
  Set<String> out=used(c,subj);
  String prefix=subj+"|";
  for(String id:correctIds(c))
   if(id.startsWith(prefix))out.add(id.substring(prefix.length()));
  for(String id:queuedIds(c))
   if(id.startsWith(prefix))out.add(id.substring(prefix.length()));
  return out;}
 static String identity(Q q){
  if(q==null)return "";
  if(q.id!=null&&!q.id.isEmpty())return q.id;
  if(q.english){
   if("match".equals(q.kind)&&q.matchWords!=null){
    String[] w=q.matchWords.clone();Arrays.sort(w);
    return "Tiếng Anh|match|"+Arrays.toString(w);}
   String ans="order".equals(q.kind)?q.answerText
    :q.opts!=null&&q.ok>=0&&q.ok<q.opts.length?q.opts[q.ok]:"";
   return "Tiếng Anh|"+q.kind+"|"+q.text+"|"+ans;}
  if("Toán".equals(q.subject))return "Toán|"+mathId(q.text);
  return q.subject+"|"+q.text;}
 static boolean isBlocked(Context c,Q q){
  String id=identity(q);
  if(correctIds(c).contains(id)||queuedIds(c).contains(id))return true;
  if(q.english)return false;
  Set<String> legacy=used(c,q.subject);
  if("Toán".equals(q.subject))return legacy.contains(mathId(q.text));
  // Bank Q.id is subject|concept; legacy stored concept (or text).
  String tail=id.startsWith(q.subject+"|")
   ?id.substring(q.subject.length()+1):id;
  return legacy.contains(tail)||legacy.contains(q.text);}
 static org.json.JSONObject qToJson(Q q){
  org.json.JSONObject o=new org.json.JSONObject();
  try{
   o.put("subject",q.subject);o.put("text",q.text);
   o.put("opts",new org.json.JSONArray(Arrays.asList(
    q.opts==null?new String[0]:q.opts)));
   o.put("ok",q.ok);o.put("level",q.level);o.put("minutes",q.minutes);
   o.put("kind",q.kind);o.put("label",q.label);o.put("speak",q.speak);
   o.put("explain",q.explain);o.put("answerText",q.answerText);
   o.put("why",q.why);o.put("id",identity(q));
   o.put("english",q.english);o.put("unitIdx",q.unitIdx);o.put("tier",q.tier);
   o.put("ai",q.ai);
   if(q.concepts!=null)o.put("concepts",
    new org.json.JSONArray(Arrays.asList(q.concepts)));
   if(q.matchWords!=null)o.put("matchWords",
    new org.json.JSONArray(Arrays.asList(q.matchWords)));
   if(q.matchOk!=null){org.json.JSONArray a=new org.json.JSONArray();
    for(int v:q.matchOk)a.put(v);o.put("matchOk",a);}
  }catch(Exception ignored){}
  return o;}
 static String[] jsonStrings(org.json.JSONObject o,String key){
  org.json.JSONArray a=o.optJSONArray(key);if(a==null)return null;
  String[] out=new String[a.length()];
  for(int i=0;i<a.length();i++)out[i]=a.optString(i,"");
  return out;}
 static Q qFromJson(org.json.JSONObject o){
  if(o==null)return null;
  try{
   Q q=new Q(o.getString("subject"),o.getString("text"),
    jsonStrings(o,"opts"),o.optInt("ok",0),
    o.optInt("level",1),o.optInt("minutes",1));
   q.kind=o.optString("kind","choice");q.label=o.optString("label","");
   q.speak=o.optString("speak","");q.explain=o.optString("explain","");
   q.answerText=o.optString("answerText","");q.why=o.optString("why","");
   q.id=o.optString("id","");q.english=o.optBoolean("english",false);
   q.unitIdx=o.optInt("unitIdx",-1);q.tier=o.optInt("tier",0);
   // Legacy snapshots predate the ai flag: infer from the
   // ai-* concept inside the identity.
   q.ai=o.optBoolean("ai",aiFromId(q.id));
   q.concepts=jsonStrings(o,"concepts");
   q.matchWords=jsonStrings(o,"matchWords");
   org.json.JSONArray a=o.optJSONArray("matchOk");
   if(a!=null){q.matchOk=new int[a.length()];
    for(int i=0;i<a.length();i++)q.matchOk[i]=a.optInt(i,0);}
   return q;
  }catch(Exception e){return null;}}
 static boolean aiFromId(String id){
  return id!=null&&id.contains("|ai-");}
 static Q pendingQ(Context c){
  try{return qFromJson(new org.json.JSONObject(
   Kids.p(c).getString("kids_quiz_pending_v2","{}")));}
  catch(Exception e){return null;}}
 static Q serve(Context c,Q q,boolean repeat){
  q.id=identity(q);q.repeat=repeat;
  if(!repeat)noteTier(c,q.tier);
  lastText=q.text;lastConcept=q.id;
  // Persist the unanswered question: process death / leaving
  // before answering returns the same question, uncounted.
  Kids.p(c).edit().putString("kids_quiz_pending_v2",
   qToJson(q).toString()).commit();
  return q;}
 // Record one answered question. The global answered counter
 // (not run/session counters) drives the 20-question spacing.
 static void recordAnswer(Context c,Q q,boolean correct){
  if(q==null)return;
  String id=identity(q);q.id=id;
  long seq=answeredSeq(c)+1;
  Set<String> done=correctIds(c);
  List<org.json.JSONObject> queue=wrongQueue(c);
  queue.removeIf(e->id.equals(e.optString("id","")));
  if(correct)done.add(id);
  else{
   done.remove(id);
   org.json.JSONObject e=new org.json.JSONObject();
   try{e.put("id",id);e.put("due",dueAfterAnswered(seq));
    e.put("order",seq);e.put("q",qToJson(q));}catch(Exception ignored){}
   queue.add(e);}
  org.json.JSONArray a=new org.json.JSONArray();
  for(org.json.JSONObject e:queue)a.put(e);
  SharedPreferences.Editor ed=Kids.p(c).edit();
  ed.putLong("kids_quiz_seq_v2",seq);
  ed.putStringSet("kids_quiz_correct_v2",done);
  ed.putString("kids_quiz_wrong_v2",a.toString());
  Q pending=pendingQ(c);
  if(pending!=null&&id.equals(identity(pending)))
   ed.remove("kids_quiz_pending_v2");
  ed.commit();}
 // Admin reset (PIN-gated kids dialog): allow repeats again.
 static void resetUsed(Context c){
  SharedPreferences.Editor e=Kids.p(c).edit();
  for(String subj:ALL_SUBJECTS)e.remove(usedKey(subj));
  e.remove("kids_quiz_correct_v2").remove("kids_quiz_wrong_v2")
   .remove("kids_quiz_pending_v2").remove("kids_quiz_seq_v2")
   .remove("kids_quiz_last_special").remove("kids_quiz_ai_slot");
  e.commit();lastText="";lastConcept="";queuedCacheKey=null;queuedCache.clear();}
 static int usedCount(Context c){
  int n=correctIds(c).size()+wrongQueue(c).size();
  for(String subj:ALL_SUBJECTS)n+=used(c,subj).size();
  return n;}
 // Canonical math identity: exact variant, except commutative
 // forms collapse (3 + 4 == 4 + 3, 3 x 4 == 4 x 3, rectangle
 // length/width swapped) so a mere operand swap never counts
 // as a new question.
 static String mathId(String text){
  java.util.regex.Matcher m=java.util.regex.Pattern
   .compile("^(\\d+) ([+×]) (\\d+) = \\?$").matcher(text);
  if(m.matches()){
   long a=Long.parseLong(m.group(1)),b=Long.parseLong(m.group(3));
   return Math.min(a,b)+" "+m.group(2)+" "+Math.max(a,b)+" = ?";}
  m=java.util.regex.Pattern.compile(
   "^Chu vi hình chữ nhật dài (\\d+) cm, rộng (\\d+) cm")
   .matcher(text);
  if(m.find()){
   long a=Long.parseLong(m.group(1)),b=Long.parseLong(m.group(2));
   return "Chu vi "+Math.min(a,b)+"x"+Math.max(a,b);}
  return text;}
 static Q newMath(Context c,int target,int correct,int step){
  for(int attempt=0;attempt<2000;attempt++){
   Q m=math(target,correct+attempt/50);
   Q q=new Q(m.subject,m.text,m.opts,m.ok,step,2);
   q.id=identity(q);
   if(!q.text.equals(lastText)&&!isBlocked(c,q))return q;}
  // Procedural space exhausted at sane ranges: derive a
  // fresh addition from the answered counter. Only reached
  // after thousands of correct math answers; still never a
  // repeat of a correct/queued question.
  long base=answeredSeq(c);
  for(long k=0;k<1000000;k++){
   long a=100000+((base+k)*37)%900000;
   long b=1000+((base+k)*91)%9000;
   Q m=numQ(a+" + "+b+" = ?",a+b,500);
   Q q=new Q(m.subject,m.text,m.opts,m.ok,step,2);
   q.id=identity(q);
   if(!isBlocked(c,q))return q;}
  Q m=math(target,correct);
  return new Q(m.subject,m.text,m.opts,m.ok,step,2);}
 // AI rotation guarantee: AI rows used to be appended after
 // the whole offline/online bank and only entered the
 // nearest-level pool by luck, so a paired TV could go a
 // whole run without one AI question. Now every other new
 // IQ/EQ slot (the first one included) serves an unused AI
 // question when the cache has one: about 1 AI question per
 // 20 asked, without changing subject proportions. When the
 // cache is empty the slot stays due, so the next IQ/EQ slot
 // tries AI again instead of skipping a turn.
 static boolean aiSlotDue(Context c){
  return Kids.p(c).getInt("kids_quiz_ai_slot",0)%2==0;}
 static void noteAiSlot(Context c,boolean servedAi){
  int n=Kids.p(c).getInt("kids_quiz_ai_slot",0);
  // Advance only when the slot was actually consumed by an
  // AI question or by an offline question on an off turn.
  Kids.p(c).edit().putInt("kids_quiz_ai_slot",n+1).commit();}
 static Q nextRun(Context c,int age,int correct,int asked){
  Q pending=pendingQ(c);
  if(pending!=null&&!pending.text.isEmpty())
   return serve(c,pending,queuedIds(c).contains(identity(pending)));
  // Due wrong repeat first, ahead of subject proportions.
  List<org.json.JSONObject> queue=wrongQueue(c);
  if(!queue.isEmpty()&&queue.get(0).optLong("due",0)<=answeredSeq(c)){
   Q q=qFromJson(queue.get(0).optJSONObject("q"));
   if(q!=null){
    // Same question, fresh option order for plain choice so
    // the child cannot memorise the letter position.
    if("choice".equals(q.kind)||"listen".equals(q.kind)){
     String ans=q.opts[q.ok];q.ok=shuffle(q.opts);
     if(!ans.equals(q.opts[q.ok]))q.ok=Arrays.asList(q.opts).indexOf(ans);}
    return serve(c,q,true);}}
  int step=correct;
  int tier=rollTier(c,asked);
  double level=Math.max(4,age+1+correct/2.0)+tier;
  int target=(int)Math.floor(level);
  boolean english=asked%20==1||asked%20==3||asked%20==5||asked%20==7
   ||asked%20==11||asked%20==13||asked%20==15||asked%20==17;
  boolean science=asked%20==0;
  boolean football=asked%20==10;
  boolean iq=asked%20==9;
  boolean eqSlot=asked%20==19;
  String[] subs={"Toán","Lịch sử","Vật lý","Sinh học","Tiếng Việt",
    "Địa lý","Công nghệ","Kỹ năng sống","An toàn","Môi trường",
    "Nghệ thuật","Thể thao","Tư duy logic"};
  String subj;
  if(english)subj="Tiếng Anh";
  else if(science)subj="Khoa học tự nhiên xã hội";
  else if(football)subj="Bóng đá";
  else if(iq)subj="IQ";
  else if(eqSlot)subj="EQ";
  else{
   List<String> open=new ArrayList<>();
   for(String s2:subs)
    if(s2.equals("Toán")||hasUnused(c,s2))open.add(s2);
   subj=open.get(R.nextInt(open.size()));
  }
  if(english){
   // English CEFR progression as before, but exact correct
   // exercises never repeat and queued-wrong words are held
   // out until their exact repeat is resolved.
   Set<String> held=queuedEnglishConcepts(c);
   for(int attempt=0;attempt<400;attempt++){
    Q eq=KidsEnglish.nextAttempt(c,step,attempt,held);
    if(eq==null)break;
    eq.id=identity(eq);
    boolean heldInMatch=false;
    if(eq.concepts!=null)for(String concept:eq.concepts)
     if(held.contains(concept))heldInMatch=true;
    if(heldInMatch||isBlocked(c,eq))continue;
    // Yellow/red need 5/6 answers: choice/listen exercises
    // only (order/match keep their shape as white questions
    // on a later slot); extra distractors from VOCAB pools.
    if(tier>0&&!expandOptions(eq,tier))continue;
    return serve(c,eq,false);}
   // Every reachable exact English exercise is correct/
   // queued: fall back to new math, never repeat a correct.
   Q mq=newMath(c,target,correct,step);
   expandOptions(mq,tier);
   return serve(c,mq,false);
  }
  if(!subj.equals("Toán")&&!hasUnused(c,subj)){
   // Fixed-slot bank exhausted (all correct/queued/legacy):
   // another open subject, else new math. No cycle reset.
   List<String> open=new ArrayList<>();
   for(String s2:ALL_SUBJECTS)
    if(!s2.equals("Toán")&&hasUnused(c,s2))open.add(s2);
   subj=open.isEmpty()?"Toán":open.get(R.nextInt(open.size()));
  }
  if(subj.equals("Toán")){
   Q mq=newMath(c,target,correct,step);
   expandOptions(mq,tier);
   return serve(c,mq,false);}
  String[][] bank=bankOf(subj);
  List<String[]> elig=new ArrayList<>();
  List<String[]> aiElig=new ArrayList<>();
  for(String[] e:bank){
   Q probe=new Q(subj,e[1],new String[]{e[2],e[3],e[4],e[5]},0,step,2);
   probe.id=subj+"|"+concept(e);
   if(!isBlocked(c,probe)){
    elig.add(e);
    if(concept(e).startsWith("ai-"))aiElig.add(e);}}
  boolean aiSlot=(iq||eqSlot);
  boolean serveAi=aiSlot&&aiSlotDue(c)&&!aiElig.isEmpty();
  if(aiSlot&&(serveAi||!aiSlotDue(c)))noteAiSlot(c,serveAi);
  if(serveAi)elig=aiElig;
  if(elig.isEmpty()){
   Q mq=newMath(c,target,correct,step);
   expandOptions(mq,tier);
   return serve(c,mq,false);}
  final double t=Math.min(18,level);
  elig.sort((a,b)->Double.compare(
   Math.abs(t-Integer.parseInt(a[0])),
   Math.abs(t-Integer.parseInt(b[0]))));
  double best=Math.abs(t-Integer.parseInt(elig.get(0)[0]));
  int pool=0;while(pool<elig.size()&&pool<16
   &&Math.abs(t-Integer.parseInt(elig.get(pool)[0]))<=best+1.0)pool++;
  String[] e=elig.get(R.nextInt(Math.max(1,pool)));
  List<String> optList=new ArrayList<>(
   Arrays.asList(e[2],e[3],e[4],e[5]));
  // AI/online rows may carry authored 4th/5th wrong options
  // (fields 8/9); prefer those for yellow/red.
  if(tier>=1&&e.length>8&&!e[8].isEmpty())optList.add(e[8]);
  if(tier>=2&&e.length>9&&!e[9].isEmpty())optList.add(e[9]);
  String[] opts=optList.toArray(new String[0]);
  Q q=new Q(subj,e[1],opts,shuffle(opts),step,2);
  if(e.length>7)q.why=e[7];
  q.id=subj+"|"+concept(e);
  q.ai=concept(e).startsWith("ai-");
  if(q.ai)AiQuiz.noteServed(c,subj);
  if(q.opts.length<optionCount(tier))expandOptions(q,tier);
  else q.tier=tier;
  return serve(c,q,false);
 }
 static String[][] bankOf(String subj){
  String[][] base=bankBase(subj);
  return merge(base,AiQuiz.rows(subj));}
 static String[][] bankBase(String subj){
  return subj.equals("Lịch sử")?HIST_ALL:subj.equals("Vật lý")?PHYS_ALL
   :subj.equals("Sinh học")?BIO_ALL:subj.equals("Tiếng Anh")?ENG_ALL
   :subj.equals("Địa lý")?GEO_ALL:subj.equals("Công nghệ")?TECH_ALL
   :subj.equals("Kỹ năng sống")?LIFE_ALL:subj.equals("An toàn")?SAFETY_ALL
   :subj.equals("Môi trường")?ENV_ALL:subj.equals("Nghệ thuật")?ART_ALL
   :subj.equals("Thể thao")?SPORT_ALL:subj.equals("Tư duy logic")?LOGIC_ALL
   :subj.equals("Khoa học tự nhiên xã hội")?SCIENCE_ALL
   :subj.equals("Bóng đá")?FOOTBALL_ALL:subj.equals("IQ")?merge(IQ_ALL,IqEqData.rows("IQ"))
   :subj.equals("EQ")?merge(EQ_ALL,IqEqData.rows("EQ")):VIET_ALL;}
 static boolean hasUnused(Context c,String subj){
  for(String[] e:bankOf(subj)){
   Q probe=new Q(subj,e[1],new String[]{e[2],e[3],e[4],e[5]},0,1,2);
   probe.id=subj+"|"+concept(e);
   if(!isBlocked(c,probe))return true;}
  return false;}
 // ---- Curated offline bank builders (fact tables below) ----
 static String[] row(int age,String q,String ok,String a,String b,String d,String concept){
  return new String[]{String.valueOf(age),q,ok,a,b,d,concept};}
 static String[][] merge(String[][] base,List<String[]> extra){
  List<String[]> all=new ArrayList<>(Arrays.asList(base));
  Set<String> seen=new HashSet<>();
  for(String[] e:all)seen.add(concept(e));
  for(String[] e:extra)if(seen.add(concept(e)))all.add(e);
  return all.toArray(new String[0][]);}
 // pairs: "key|value" in rough difficulty order; question
 // template with %s=key, distractors are neighbouring values.
 static List<String[]> pairQs(String[] pairs,int age0,int per,
   String tmpl,String conceptPrefix){
  List<String[]> out=new ArrayList<>();
  for(int i=0;i<pairs.length;i++){
   String[] kv=pairs[i].split("\\|",2);
   String[] w=new String[3];int n=0;
   for(int k=0;n<3&&k<pairs.length;k++){
    String v=pairs[(i+7+k)%pairs.length].split("\\|",2)[1];
    boolean dup=v.equals(kv[1]);
    for(int j=0;j<n;j++)if(w[j].equals(v))dup=true;
    if(!dup)w[n++]=v;}
   out.add(row(Math.min(14,age0+i/Math.max(1,per)),
    String.format(tmpl,kv[0]),kv[1],w[0],w[1],w[2],
    conceptPrefix+kv[0].toLowerCase()));}
  return out;}
 // specs: "age|question|correct|wrong1|wrong2|wrong3|concept"
 // with an optional 8th field: explanation shown when wrong.
 static List<String[]> specQs(String[] specs){
  List<String[]> out=new ArrayList<>();
  for(String sp:specs){String[] f=sp.split("\\|",-1);
   String[] r=row(Integer.parseInt(f[0]),f[1],f[2],f[3],f[4],f[5],f[6]);
   if(f.length>7)r=new String[]{r[0],r[1],r[2],r[3],r[4],r[5],r[6],f[7]};
   out.add(r);}
  return out;}
 // Animal classification: each animal is one concept; the
 // three wrong options come from the other classes.
 static List<String[]> animalQs(){
  String[][] cls={{"động vật có vú","chó","mèo","bò","ngựa","voi","hổ","khỉ","thỏ","gấu","sư tử","hươu","dơi"},
   {"chim","gà","vịt","chim sẻ","đại bàng","cú","chim cánh cụt","hạc","cò","vẹt","chim bồ câu","đà điểu","chim yến"},
   {"cá","cá chép","cá rô","cá mập","cá ngừ","cá hồi","cá trê","cá vàng","cá đuối","cá kiếm","cá thu","cá basa","lươn"},
   {"côn trùng","kiến","ong","bướm","chuồn chuồn","dế","ve sầu","bọ rùa","muỗi","ruồi","cào cào","bọ ngựa","đom đóm"}};
  List<String[]> out=new ArrayList<>();
  for(int cix=0;cix<cls.length;cix++)
   for(int i=1;i<cls[cix].length;i++){
    String name=cls[cix][i];String[] w=new String[3];
    for(int k=0;k<3;k++)
     w[k]=cls[(cix+k+1)%cls.length][1+(i+k*3)%(cls[0].length-1)];
    out.add(row(6+((cix*12+i)%9),
     "Con "+name+" thuộc nhóm nào?",cls[cix][0],w[0],w[1],w[2],
     "bio:animal:"+name));}
  return out;}
 static int shuffle(String[] o){
  int ok=0;
  for(int i=o.length-1;i>0;i--){int j=R.nextInt(i+1);
   String t=o[i];o[i]=o[j];o[j]=t;if(ok==i)ok=j;else if(ok==j)ok=i;}
  return ok;
 }
 static Q numQ(String text,long ans,long spread){
  Set<Long> seen=new HashSet<>();seen.add(ans);
  String[] o=new String[4];o[0]=String.valueOf(ans);
  for(int i=1;i<4;i++){long v;
   do{v=ans+(R.nextInt((int)(spread*2+1))-spread);}while(v==ans||seen.contains(v)||v<0);
   seen.add(v);o[i]=String.valueOf(v);}
  return new Q("Toán",text,o,shuffle(o));
 }
 static Q math(int age){return math(age,0);}
 // boost = correct answers so far in the run: operand ranges
 // grow a little with EVERY correct answer (finer than the
 // half-year level), capped so numbers stay sane.
 static Q math(int age,int boost){
  int a,b;int g=Math.min(24,Math.max(0,boost));
  if(age<=6){a=2+R.nextInt(8+g/2);b=2+R.nextInt(8+g/2);
   return R.nextBoolean()?numQ(a+" + "+b+" = ?",a+b,3)
    :numQ((a+b)+" - "+b+" = ?",a,3);}
  if(age<=8){int t=R.nextInt(3);
   if(t==0){a=15+R.nextInt(80+8*g);b=12+R.nextInt(70+7*g);
    return numQ(a+" + "+b+" = ?",a+b,12);}
   if(t==1){a=2+R.nextInt(8+g/3);b=2+R.nextInt(8+g/3);
    return numQ(a+" × "+b+" = ?",a*b,10);}
   a=40+R.nextInt(60+10*g);b=11+R.nextInt(35+5*g);
   return numQ(a+" - "+b+" = ?",a-b,12);}
  if(age<=10){int t=R.nextInt(6);
   if(t==4){a=2+R.nextInt(9+g/2);b=2+R.nextInt(6);
    return numQ("Dãy số "+a+", "+(a+b)+", "+(a+2*b)+", … Số tiếp theo là bao nhiêu?",a+3*b,8);}
   if(t==5){a=2+R.nextInt(8);b=a*(2+R.nextInt(6));
    return numQ("Một phần "+a+" của "+b+" là bao nhiêu?",b/a,6);}
   if(t==0){a=12+R.nextInt(40+6*g);b=3+R.nextInt(7+g/3);
    return numQ(a+" × "+b+" = ?",a*b,25);}
   if(t==1){b=3+R.nextInt(9+g/3);a=b*(4+R.nextInt(12+g));
    return numQ(a+" : "+b+" = ?",a/b,6);}
   if(t==2){a=2+R.nextInt(9);b=2*a*(1+R.nextInt(3));
    return numQ("Một nửa của "+b+" là bao nhiêu?",b/2,8);}
   a=120+R.nextInt(700+80*g);b=80+R.nextInt(500+60*g);
   return numQ(a+" + "+b+" = ?",a+b,60);}
  if(age<=12){int t=R.nextInt(6);
   if(t==4){a=3+R.nextInt(15+g);b=2+R.nextInt(12+g);
    return numQ("Diện tích hình chữ nhật dài "+a+" cm, rộng "+b+" cm là bao nhiêu cm²?",a*b,25);}
   if(t==5){a=3+R.nextInt(20+g);b=3+R.nextInt(9);
    return numQ("Dãy số "+a+", "+(a+b)+", "+(a+2*b)+", "+(a+3*b)+", … Số tiếp theo là bao nhiêu?",a+4*b,12);}
   if(t==0){a=15+R.nextInt(60+7*g);b=11+R.nextInt(30+4*g);
    return numQ(a+" × "+b+" = ?",a*b,120);}
   if(t==1){a=4*(5+R.nextInt(18+3*g));
    return numQ("25% của "+a+" là bao nhiêu?",a/4,10);}
   if(t==2){a=3+R.nextInt(15+g);
    return numQ(a+"² = ?",a*a,30);}
   a=2+R.nextInt(20+2*g);b=3+R.nextInt(20+2*g);
   return numQ("Chu vi hình chữ nhật dài "+a+" cm, rộng "+b+" cm là bao nhiêu cm?",
    2*(a+b),10);}
  if(age>=16){int t=R.nextInt(4);int k=age-15;
   if(t==0){a=12+R.nextInt(30+10*k);b=11+R.nextInt(25+8*k);
    return numQ(a+" × "+b+" = ?",a*b,200+80*k);}
   if(t==1){a=5+R.nextInt(15+4*k);
    return numQ(a+"³ = ?",a*a*a,300+150*k);}
   if(t==2){a=3+R.nextInt(12+3*k);b=2+R.nextInt(9+2*k);
    return numQ("("+a+" + "+b+")² - "+(a*a)+" = ?",(a+b)*(a+b)-a*a,60+20*k);}
   a=40*(3+R.nextInt(12+3*k));
   return numQ("35% của "+a+" là bao nhiêu?",a*35/100,40+10*k);}
  int t=R.nextInt(4);
  if(t==0){a=4+R.nextInt(30+3*g);b=3+R.nextInt(25+3*g);
   return numQ(a+"x + "+(a*b)+" = "+(a*b+a*7)+", x = ?",7,5);}
  if(t==1){a=6+R.nextInt(20+2*g);
   return numQ("√"+(a*a)+" = ?",a,5);}
  if(t==2){a=3+R.nextInt(12+g);b=4+R.nextInt(12+g);
   return numQ("Diện tích tam giác đáy "+(2*a)+" cm, cao "+b+" cm là bao nhiêu cm²?",
    a*b,20);}
  a=20*(3+R.nextInt(15+2*g));
  return numQ("15% của "+a+" là bao nhiêu?",a*15/100,15);
 }
 // Bank rows: minAge, question, correct, wrong x3.
 static final String[][] HIST={
  {"7","Thủ đô của Việt Nam là thành phố nào?","Hà Nội","Huế","Đà Nẵng","Cần Thơ"},
  {"8","Ngày Quốc khánh Việt Nam là ngày nào?","2/9","30/4","1/5","19/8"},
  {"9","Ai là vị vua đầu tiên của nước Việt Nam độc lập thời Ngô?","Ngô Quyền","Lý Thái Tổ","Trần Hưng Đạo","Quang Trung"},
  {"10","Chiến thắng Điện Biên Phủ diễn ra năm nào?","1954","1945","1975","1968"},
  {"10","Bác Hồ đọc Tuyên ngôn Độc lập tại đâu?","Quảng trường Ba Đình","Bến Nhà Rồng","Phủ Chủ tịch","Cột cờ Hà Nội"},
  {"11","Triều đại nào xây dựng kinh thành Huế?","Nhà Nguyễn","Nhà Lê","Nhà Lý","Nhà Trần"},
  {"12","Cuộc khởi nghĩa Hai Bà Trưng diễn ra vào thế kỷ nào?","Thế kỷ 1","Thế kỷ 5","Thế kỷ 10","Thế kỷ 15"},
  {"13","Hiệp định Genève chia cắt Việt Nam ở vĩ tuyến nào?","17","16","18","20"},
 };
 static final String[][] PHYS={
  {"7","Mặt Trời mọc ở hướng nào?","Hướng đông","Hướng tây","Hướng nam","Hướng bắc"},
  {"8","Nước đóng băng ở nhiệt độ nào?","0°C","10°C","-10°C","5°C"},
  {"9","Vật nào sau đây là nguồn sáng?","Mặt Trời","Mặt Trăng","Gương","Bóng đèn tắt"},
  {"10","Đơn vị đo độ dài chuẩn là gì?","Mét","Kilôgam","Giây","Lít"},
  {"11","Âm thanh truyền nhanh nhất trong môi trường nào?","Chất rắn","Chất lỏng","Chất khí","Chân không"},
  {"12","Lực hút mọi vật về Trái Đất gọi là gì?","Trọng lực","Lực ma sát","Lực đẩy","Lực từ"},
  {"13","Đơn vị của lực là gì?","Newton","Joule","Watt","Pascal"},
  {"13","Ánh sáng truyền trong chân không với tốc độ khoảng bao nhiêu?","300.000 km/s","30.000 km/s","3.000 km/s","1.000 km/s"},
 };
 static final String[][] BIO={
  {"6","Con vật nào đẻ trứng?","Con gà","Con chó","Con mèo","Con bò"},
  {"7","Cây xanh cần gì để quang hợp?","Ánh sáng mặt trời","Bóng tối","Gió mạnh","Tiếng ồn"},
  {"8","Bộ phận nào của cây hút nước từ đất?","Rễ","Lá","Hoa","Quả"},
  {"9","Con người hít vào khí nào để sống?","Ôxi","Cacbonic","Nitơ tinh khiết","Hiđrô"},
  {"10","Cơ quan nào bơm máu đi khắp cơ thể?","Tim","Phổi","Gan","Thận"},
  {"11","Động vật nào là động vật có vú?","Cá voi","Cá mập","Chim cánh cụt","Ếch"},
  {"12","Tế bào là gì?","Đơn vị cấu tạo nhỏ nhất của cơ thể sống","Một loại vi khuẩn","Một bộ phận của xương","Chất lỏng trong máu"},
  {"13","ADN nằm chủ yếu ở đâu trong tế bào?","Nhân tế bào","Màng tế bào","Tế bào chất","Không bào"},
 };
 static final String[][] ENG={
  {"6","\"Cat\" trong tiếng Anh nghĩa là con gì?","Con mèo","Con chó","Con chim","Con cá"},
  {"7","Số \"five\" là số mấy?","5","3","7","9"},
  {"8","\"Good morning\" nghĩa là gì?","Chào buổi sáng","Chào buổi tối","Tạm biệt","Cảm ơn"},
  {"9","Màu \"blue\" là màu gì?","Xanh dương","Đỏ","Vàng","Xanh lá"},
  {"10","\"I go to school\" nghĩa là gì?","Tôi đi học","Tôi đi ngủ","Tôi ăn cơm","Tôi chơi bóng"},
  {"11","Quá khứ của \"go\" là gì?","Went","Goed","Gone to","Going"},
  {"12","\"Library\" là nơi nào?","Thư viện","Bệnh viện","Chợ","Sân bay"},
  {"13","Câu nào đúng ngữ pháp?","She doesn't like coffee.","She don't like coffee.","She not like coffee.","She isn't like coffee."},
 };
 static final String[][] VIET={
  {"6","Từ nào chỉ con vật?","Con mèo","Cái bàn","Quyển sách","Ngôi nhà"},
  {"7","\"Chăm chỉ\" trái nghĩa với từ nào?","Lười biếng","Thông minh","Nhanh nhẹn","Hiền lành"},
  {"8","Câu \"Bé đi học.\" có mấy tiếng?","3","2","4","5"},
  {"9","Từ nào là động từ trong câu \"Em đọc sách\"?","Đọc","Em","Sách","Cả câu không có"},
  {"10","\"Non sông\" là từ ghép chỉ điều gì?","Đất nước","Ngọn núi","Dòng sông","Quê hương nhỏ"},
  {"11","Dấu phẩy trong câu dùng để làm gì?","Ngăn cách các bộ phận trong câu","Kết thúc câu hỏi","Thể hiện cảm xúc","Nối hai từ ghép"},
  {"12","Từ \"chúng ta\" thuộc loại từ nào?","Đại từ","Danh từ","Động từ","Tính từ"},
  {"13","Biện pháp tu từ trong \"Mặt trời như quả cầu lửa\" là gì?","So sánh","Nhân hoá","Ẩn dụ","Hoán dụ"},
 };

 // ---- Fact tables for the expanded bank ----
 static final String[] VOCAB={
  "apple|quả táo","banana|quả chuối","orange|quả cam","grape|quả nho",
  "mango|quả xoài","lemon|quả chanh","watermelon|quả dưa hấu","pineapple|quả dứa",
  "strawberry|quả dâu tây","peach|quả đào","dog|con chó","bird|con chim",
  "elephant|con voi","tiger|con hổ","lion|con sư tử","monkey|con khỉ",
  "rabbit|con thỏ","turtle|con rùa","book|quyển sách","pencil|bút chì",
  "school|trường học","teacher|giáo viên","student|học sinh","friend|bạn bè",
  "family|gia đình","house|ngôi nhà","door|cánh cửa","window|cửa sổ",
  "table|cái bàn","chair|cái ghế","water|nước","milk|sữa",
  "rice|cơm","bread|bánh mì","egg|quả trứng","sun|mặt trời",
  "moon|mặt trăng","star|ngôi sao","rain|mưa","wind|gió",
  "cloud|đám mây","tree|cái cây","flower|bông hoa","river|dòng sông",
  "mountain|ngọn núi","sea|biển","happy|vui vẻ","sad|buồn",
  "big|to lớn","small|nhỏ bé","fast|nhanh","slow|chậm",
  "hot|nóng","cold|lạnh","beautiful|đẹp","brave|dũng cảm",
  "careful|cẩn thận","quiet|yên lặng","journey|chuyến đi","museum|bảo tàng",
  "hospital|bệnh viện","market|chợ","bridge|cây cầu","village|ngôi làng",
  "city|thành phố","weather|thời tiết","season|mùa","morning|buổi sáng",
  "evening|buổi tối","yesterday|hôm qua","tomorrow|ngày mai","because|bởi vì",
  "however|tuy nhiên","although|mặc dù","environment|môi trường","knowledge|kiến thức",
  "invention|phát minh","protect|bảo vệ","discover|khám phá","important|quan trọng"};
 static final String[] CAPITALS={
  "Thái Lan|Bangkok","Lào|Viêng Chăn","Campuchia|Phnom Penh","Malaysia|Kuala Lumpur",
  "Indonesia|Jakarta","Philippines|Manila","Myanmar|Naypyidaw","Trung Quốc|Bắc Kinh",
  "Nhật Bản|Tokyo","Hàn Quốc|Seoul","Ấn Độ|New Delhi","Pháp|Paris",
  "Anh|London","Đức|Berlin","Ý|Rome","Tây Ban Nha|Madrid",
  "Nga|Moskva","Hoa Kỳ|Washington","Canada|Ottawa","Úc|Canberra",
  "Brazil|Brasília","Ai Cập|Cairo","Kenya|Nairobi","Thổ Nhĩ Kỳ|Ankara",
  "Hy Lạp|Athens","Hà Lan|Amsterdam","Thụy Điển|Stockholm","Na Uy|Oslo",
  "Đan Mạch|Copenhagen","Phần Lan|Helsinki","Ba Lan|Warsaw","Bồ Đào Nha|Lisbon",
  "Áo|Vienna","Thụy Sĩ|Bern","Bỉ|Brussels","Ireland|Dublin",
  "Iceland|Reykjavik","New Zealand|Wellington","Argentina|Buenos Aires","Chile|Santiago",
  "Peru|Lima","Mexico|Mexico City","Nam Phi|Pretoria"};
 static final String[] UNITS={
  "khối lượng|Kilôgam","thời gian|Giây","nhiệt độ|Độ C","cường độ dòng điện|Ampe",
  "hiệu điện thế|Vôn","điện trở|Ôm","công suất|Oát","năng lượng|Jun",
  "áp suất|Pascal","tần số|Héc","diện tích|Mét vuông","góc|Độ",
  "thể tích|Mét khối","tốc độ|Mét trên giây"};
 static final String[] ANTONYMS={
  "lớn|nhỏ","nhanh|chậm","nóng|lạnh","cao|thấp","dài|ngắn","rộng|hẹp",
  "nặng|nhẹ","mạnh|yếu","vui|buồn","đẹp|xấu","sạch|bẩn","sáng|tối",
  "mới|cũ","gần|xa","trên|dưới","trước|sau","vào|ra","lên|xuống",
  "mở|đóng","bắt đầu|kết thúc","thắng|thua","đúng|sai","thật|giả",
  "giàu|nghèo","đông đúc|vắng vẻ","dũng cảm|nhút nhát","hiền|dữ",
  "cẩn thận|cẩu thả","yên lặng|ồn ào","đầy|vơi","cứng|mềm","khô|ướt",
  "ngọt|đắng","thơm|hôi","may mắn|xui xẻo","hòa bình|chiến tranh"};
 static final String[] PHYS_FACTS={
  "8|Hành tinh nào gần Mặt Trời nhất?|Sao Thủy|Sao Kim|Trái Đất|Sao Hỏa|phys:mercury",
  "9|Hành tinh nào lớn nhất trong hệ Mặt Trời?|Sao Mộc|Sao Thổ|Trái Đất|Sao Hải Vương|phys:jupiter",
  "8|Hành tinh nào được gọi là hành tinh đỏ?|Sao Hỏa|Sao Kim|Sao Mộc|Sao Thủy|phys:mars",
  "9|Hành tinh nào có vành đai rõ nhất?|Sao Thổ|Sao Hỏa|Trái Đất|Sao Kim|phys:saturn",
  "7|Vệ tinh tự nhiên của Trái Đất là gì?|Mặt Trăng|Mặt Trời|Sao Kim|Sao Hỏa|phys:moon",
  "9|Nước sôi ở nhiệt độ nào trên mặt biển?|100°C|80°C|90°C|120°C|phys:boil",
  "8|Nam châm hút mạnh vật làm bằng gì?|Sắt|Gỗ|Nhựa|Thủy tinh|phys:magnet",
  "9|Bóng của vật xuất hiện vì điều gì?|Ánh sáng bị vật chắn lại|Vật phát ra bóng|Gió thổi bóng|Mặt đất hút bóng|phys:shadow",
  "10|Vật liệu nào dẫn điện tốt?|Đồng|Cao su|Gỗ khô|Nhựa|phys:conductor",
  "10|Vật liệu nào cách điện tốt?|Cao su|Đồng|Nhôm|Sắt|phys:insulator",
  "11|Lực ma sát có tác dụng gì với chuyển động?|Cản trở chuyển động|Làm vật nhẹ hơn|Tăng khối lượng|Làm vật trong suốt|phys:friction",
  "11|Hiện tượng nào do quán tính?|Người ngả về phía trước khi xe phanh gấp|Nước sôi|Băng tan|Cầu vồng|phys:inertia",
  "10|Âm thanh cần điều gì để truyền đi?|Môi trường vật chất|Chân không|Bóng tối|Nam châm|phys:sound-medium",
  "11|Trong chân không, âm thanh có truyền được không?|Không|Có, rất nhanh|Chỉ truyền ban đêm|Chỉ truyền khi nóng|phys:sound-vacuum",
  "10|Cái nào truyền nhanh hơn?|Ánh sáng|Âm thanh|Gió|Dòng nước|phys:light-speed-compare",
  "11|Cầu vồng xuất hiện do ánh sáng bị gì trong giọt nước?|Tán sắc|Đóng băng|Hút bởi nam châm|Phát ra âm thanh|phys:rainbow",
  "12|Thủy triều chủ yếu do lực hút của thiên thể nào?|Mặt Trăng|Sao Hỏa|Sao Kim|Sao Mộc|phys:tide",
  "11|Nhật thực xảy ra khi nào?|Mặt Trăng che Mặt Trời|Trái Đất che Mặt Trăng|Mặt Trời che Trái Đất|Sao Kim che Mặt Trời|phys:solar-eclipse",
  "11|Nguyệt thực xảy ra khi nào?|Trái Đất che ánh sáng tới Mặt Trăng|Mặt Trăng che Mặt Trời|Mây che Mặt Trăng|Mặt Trời tắt|phys:lunar-eclipse",
  "12|Ngày và đêm luân phiên do điều gì?|Trái Đất tự quay quanh trục|Mặt Trăng quay quanh Trái Đất|Mặt Trời quay quanh Trái Đất|Trái Đất đứng yên|phys:day-night",
  "12|Một năm là thời gian Trái Đất làm gì?|Quay một vòng quanh Mặt Trời|Tự quay một vòng|Quay quanh Mặt Trăng|Đứng yên|phys:year",
  "11|Quá trình chất lỏng biến thành chất khí gọi là gì?|Bay hơi|Ngưng tụ|Đông đặc|Nóng chảy|phys:evaporation",
  "11|Quá trình chất khí biến thành chất lỏng gọi là gì?|Ngưng tụ|Bay hơi|Thăng hoa|Đông đặc|phys:condensation",
  "10|Quá trình chất rắn biến thành chất lỏng gọi là gì?|Nóng chảy|Đông đặc|Bay hơi|Ngưng tụ|phys:melting",
  "10|Quá trình chất lỏng biến thành chất rắn gọi là gì?|Đông đặc|Nóng chảy|Thăng hoa|Bay hơi|phys:freezing",
  "12|Áp suất nước thay đổi thế nào khi xuống sâu hơn?|Tăng lên|Giảm xuống|Không đổi|Bằng không|phys:pressure-depth",
  "12|Vật nổi trên nước nhờ lực nào?|Lực đẩy của nước|Trọng lực tăng|Ma sát của không khí|Lực từ|phys:buoyancy",
  "10|Pin biến năng lượng nào thành điện năng?|Hóa năng|Quang năng|Âm năng|Cơ năng của gió|phys:battery",
  "11|Đèn điện sáng khi mạch điện ở trạng thái nào?|Mạch kín|Mạch hở|Không có pin|Dây bị đứt|phys:circuit",
  "12|Gương phẳng tạo ảnh có tính chất nào?|Ảnh ảo, bằng vật|Ảnh thật, nhỏ hơn|Ảnh thật, lớn hơn|Không có ảnh|phys:mirror"};
 static final String[] BIO_FACTS={
  "8|Bộ phận nào của cây thực hiện quang hợp chủ yếu?|Lá|Rễ|Hoa|Thân gỗ|bio:photosynthesis-organ",
  "9|Khí nào được cây thải ra khi quang hợp?|Ôxi|Cacbonic|Nitơ|Hiđrô|bio:photosynthesis-gas",
  "9|Khí nào cây hấp thụ để quang hợp?|Cacbonic|Ôxi|Nitơ tinh khiết|Hiđrô|bio:photosynthesis-co2",
  "10|Cơ quan nào giúp con người hô hấp?|Phổi|Tim|Gan|Dạ dày|bio:lungs",
  "10|Cơ quan nào tiêu hóa thức ăn chủ yếu?|Dạ dày và ruột|Phổi|Tim|Não|bio:digestion",
  "11|Bộ phận nào điều khiển mọi hoạt động của cơ thể?|Não|Tim|Phổi|Gan|bio:brain",
  "10|Xương có vai trò gì?|Nâng đỡ và bảo vệ cơ thể|Bơm máu|Hô hấp|Tiêu hóa|bio:bones",
  "11|Máu vận chuyển điều gì tới các tế bào?|Ôxi và chất dinh dưỡng|Chỉ nước|Chỉ muối|Không khí khô|bio:blood",
  "9|Ếch con (nòng nọc) sống ở đâu?|Dưới nước|Trên cây|Trong hang khô|Trên núi cao|bio:tadpole",
  "9|Bướm phát triển qua giai đoạn nào trước khi thành bướm?|Sâu và nhộng|Trứng cá|Nòng nọc|Hạt giống|bio:butterfly",
  "10|Động vật ăn cỏ chủ yếu ăn gì?|Thực vật|Thịt|Côn trùng|Cá|bio:herbivore",
  "10|Động vật ăn thịt chủ yếu ăn gì?|Thịt động vật khác|Lá cây|Hoa quả|Hạt|bio:carnivore",
  "11|Vi khuẩn là sinh vật có đặc điểm nào?|Đơn bào, rất nhỏ|Nhiều tế bào lớn|Là thực vật|Là động vật có xương|bio:bacteria",
  "11|Nấm lấy dinh dưỡng bằng cách nào?|Hấp thụ từ chất hữu cơ|Quang hợp|Săn mồi|Sống nhờ ánh sáng|bio:fungi",
  "12|Chuỗi thức ăn bắt đầu thường từ sinh vật nào?|Thực vật|Động vật ăn thịt|Vi khuẩn phân hủy|Con người|bio:food-chain",
  "9|Hạt nảy mầm cần điều kiện nào?|Nước, không khí và nhiệt độ thích hợp|Bóng tối tuyệt đối|Gió mạnh|Tiếng ồn|bio:germination",
  "10|Hoa có vai trò gì đối với cây?|Sinh sản|Hút nước|Quang hợp chính|Nâng đỡ cây|bio:flower",
  "11|Quả hình thành từ bộ phận nào của hoa?|Bầu nhụy|Cánh hoa|Đài hoa|Nhị hoa|bio:fruit",
  "12|Gen là gì?|Đoạn ADN mang thông tin di truyền|Một loại tế bào máu|Một cơ quan|Một loại vitamin|bio:gene",
  "10|Vitamin D giúp cơ thể hấp thụ chất nào?|Canxi|Sắt|Kẽm|Iốt|bio:vitamin-d"};
 static final String[] HIST_FACTS={
  "9|Ai là người lãnh đạo cuộc khởi nghĩa Lam Sơn?|Lê Lợi|Ngô Quyền|Lý Thường Kiệt|Trần Quốc Tuấn|hist:lam-son",
  "10|Chiến thắng Bạch Đằng năm 938 gắn với vị tướng nào?|Ngô Quyền|Trần Hưng Đạo|Lê Lợi|Quang Trung|hist:bach-dang-938",
  "10|Vị tướng nào gắn với chiến thắng Bạch Đằng năm 1288?|Trần Hưng Đạo|Ngô Quyền|Lý Thái Tổ|Nguyễn Huệ|hist:bach-dang-1288",
  "11|Kinh đô đầu tiên của nước Đại Việt thời Lý là đâu?|Thăng Long|Hoa Lư|Phú Xuân|Cổ Loa|hist:thang-long",
  "10|Ai dời đô từ Hoa Lư về Thăng Long năm 1010?|Lý Thái Tổ|Lý Thánh Tông|Trần Thái Tông|Lê Thái Tổ|hist:doi-do",
  "11|Quốc hiệu Đại Việt được đặt dưới triều vua nào?|Lý Thánh Tông|Lý Thái Tổ|Trần Nhân Tông|Lê Thánh Tông|hist:dai-viet",
  "12|Bộ luật Hồng Đức được ban hành dưới triều đại nào?|Nhà Lê sơ|Nhà Lý|Nhà Trần|Nhà Nguyễn|hist:hong-duc",
  "11|Chiến thắng Ngọc Hồi - Đống Đa gắn với vị vua nào?|Quang Trung|Gia Long|Lê Lợi|Ngô Quyền|hist:dong-da",
  "10|Ngày 30/4/1975 là sự kiện gì?|Giải phóng miền Nam, thống nhất đất nước|Quốc khánh|Chiến thắng Điện Biên Phủ|Khởi nghĩa Hai Bà Trưng|hist:30-4",
  "10|Ngày 19/8/1945 gắn với sự kiện nào?|Cách mạng tháng Tám thành công ở Hà Nội|Quốc khánh|Giải phóng Điện Biên|Thống nhất đất nước|hist:19-8",
  "11|Bến Nhà Rồng gắn với sự kiện nào năm 1911?|Nguyễn Tất Thành ra đi tìm đường cứu nước|Bác Hồ đọc Tuyên ngôn|Ký hiệp định Genève|Chiến thắng Điện Biên Phủ|hist:ben-nha-rong",
  "12|Hiệp định Paris về Việt Nam được ký năm nào?|1973|1954|1968|1975|hist:paris-1973",
  "11|Vạn Lý Trường Thành nằm ở quốc gia nào?|Trung Quốc|Nhật Bản|Hàn Quốc|Ấn Độ|hist:great-wall",
  "11|Kim tự tháp nổi tiếng nhất nằm ở quốc gia nào?|Ai Cập|Hy Lạp|Ý|Mexico|hist:pyramid",
  "12|Đế chế La Mã cổ đại có thủ đô là thành phố nào?|Rome|Athens|Paris|London|hist:rome",
  "12|Cuộc cách mạng công nghiệp bắt đầu ở quốc gia nào?|Anh|Pháp|Đức|Hoa Kỳ|hist:industrial",
  "11|Người đầu tiên đặt chân lên Mặt Trăng là ai?|Neil Armstrong|Yuri Gagarin|Buzz Aldrin|Michael Collins|hist:moon-landing",
  "11|Người đầu tiên bay vào vũ trụ là ai?|Yuri Gagarin|Neil Armstrong|Alan Shepard|Valentina Tereshkova|hist:first-space",
  "10|Thế vận hội Olympic bắt nguồn từ quốc gia cổ đại nào?|Hy Lạp|Ai Cập|La Mã|Ba Tư|hist:olympics",
  "12|Chiến tranh thế giới thứ hai kết thúc năm nào?|1945|1918|1939|1954|hist:ww2-end"};
 static final String[] VIET_FACTS={
  "8|Từ nào là tính từ trong câu \"Bông hoa đỏ thắm\"?|Đỏ thắm|Bông|Hoa|Câu không có tính từ|viet:adjective-flower",
  "9|Chủ ngữ trong câu \"Chim hót líu lo\" là từ nào?|Chim|Hót|Líu lo|Cả câu|viet:subject-bird",
  "9|Vị ngữ trong câu \"Em bé ngủ say\" là gì?|Ngủ say|Em bé|Em|Bé|viet:predicate-baby",
  "10|Dấu chấm hỏi dùng ở cuối loại câu nào?|Câu hỏi|Câu kể|Câu cảm|Câu khiến|viet:question-mark",
  "10|Dấu chấm than dùng để thể hiện điều gì?|Cảm xúc mạnh|Câu hỏi|Liệt kê|Kết thúc câu kể|viet:exclamation",
  "11|Từ ghép đẳng lập là từ ghép có các tiếng quan hệ thế nào?|Ngang hàng về nghĩa|Chính phụ|Một tiếng không có nghĩa|Trái nghĩa hoàn toàn|viet:compound-equal",
  "11|Từ láy là từ có các tiếng quan hệ thế nào?|Lặp lại âm đầu hoặc vần|Trái nghĩa|Cùng là danh từ|Không liên quan|viet:reduplicative",
  "12|Câu ghép là câu có đặc điểm nào?|Từ hai cụm chủ - vị trở lên|Chỉ một từ|Không có vị ngữ|Chỉ có chủ ngữ|viet:complex-sentence",
  "10|Thành ngữ \"nước chảy đá mòn\" khuyên điều gì?|Kiên trì bền bỉ|Nhanh chóng vội vàng|Tiết kiệm nước|Tránh xa sông suối|viet:idiom-water",
  "10|Tục ngữ \"Có công mài sắt, có ngày nên kim\" khuyên điều gì?|Kiên trì luyện tập|Mài sắt mỗi ngày|Làm kim để bán|Tránh lao động|viet:proverb-iron",
  "11|Biện pháp nhân hoá là gì?|Gán đặc điểm của người cho vật|So sánh hai vật|Lặp lại một từ|Nói giảm nói tránh|viet:personification",
  "12|Ẩn dụ là biện pháp tu từ dựa trên điều gì?|Sự tương đồng giữa hai sự vật|Sự đối lập|Sự lặp lại|Âm thanh giống nhau|viet:metaphor",
  "9|Từ \"học sinh\" là danh từ chỉ điều gì?|Người|Con vật|Đồ vật|Hiện tượng|viet:noun-student",
  "10|Số từ trong câu \"Ba bạn đi học\" là từ nào?|Ba|Bạn|Đi|Học|viet:numeral-three",
  "11|Quan hệ từ trong câu \"Vì mưa nên đường trơn\" là cặp nào?|Vì...nên|Mưa...đường|Đường...trơn|Vì...mưa|viet:conjunction-because"};
 static final String[] GEO_FACTS={
  "7|Đại dương nào lớn nhất trên Trái Đất?|Thái Bình Dương|Đại Tây Dương|Ấn Độ Dương|Bắc Băng Dương|geo:pacific",
  "8|Châu lục nào lớn nhất thế giới?|Châu Á|Châu Phi|Châu Âu|Châu Mỹ|geo:asia",
  "9|Đỉnh núi cao nhất thế giới là đỉnh nào?|Everest|Fansipan|Kilimanjaro|Mont Blanc|geo:everest",
  "8|Đỉnh núi cao nhất Việt Nam là đỉnh nào?|Fansipan|Bà Đen|Langbiang|Bạch Mã|geo:fansipan",
  "9|Sa mạc nóng lớn nhất thế giới là sa mạc nào?|Sahara|Gobi|Arabia|Kalahari|geo:sahara",
  "8|Việt Nam nằm ở khu vực nào của châu Á?|Đông Nam Á|Đông Á|Nam Á|Trung Á|geo:vietnam-region",
  "9|Sông nào chảy qua thủ đô Hà Nội?|Sông Hồng|Sông Mekong|Sông Đồng Nai|Sông Hương|geo:red-river",
  "10|Đồng bằng sông Cửu Long nằm ở miền nào của Việt Nam?|Miền Nam|Miền Bắc|Miền Trung|Tây Nguyên|geo:mekong-delta",
  "10|Vịnh Hạ Long thuộc tỉnh nào?|Quảng Ninh|Hải Phòng|Thanh Hóa|Nghệ An|geo:ha-long",
  "9|Đảo lớn nhất Việt Nam là đảo nào?|Phú Quốc|Cát Bà|Côn Đảo|Lý Sơn|geo:phu-quoc",
  "10|Đường xích đạo chia Trái Đất thành hai bán cầu nào?|Bắc và Nam|Đông và Tây|Trên và dưới|Trái và phải|geo:equator",
  "11|Kinh tuyến gốc đi qua đài thiên văn nào ở Anh?|Greenwich|Oxford|Cambridge|London Eye|geo:greenwich",
  "10|Bản đồ dùng ký hiệu màu xanh dương thường chỉ điều gì?|Sông, hồ, biển|Núi cao|Rừng|Thành phố|geo:map-blue",
  "9|Hướng nào đối diện với hướng đông?|Hướng tây|Hướng nam|Hướng bắc|Hướng đông nam|geo:west",
  "11|Khí hậu nhiệt đới gió mùa có đặc điểm nào?|Nóng ẩm, mưa theo mùa|Lạnh quanh năm|Khô hạn quanh năm|Tuyết rơi quanh năm|geo:monsoon",
  "10|Vùng đất thấp, bằng phẳng ven sông gọi là gì?|Đồng bằng|Cao nguyên|Thung lũng sâu|Sa mạc|geo:plain",
  "11|Cao nguyên là vùng đất có đặc điểm nào?|Cao và tương đối bằng phẳng|Thấp hơn mực nước biển|Luôn ngập nước|Chỉ có cát|geo:plateau",
  "10|Núi lửa phun ra chất nóng chảy gọi là gì?|Dung nham|Nước ngầm|Cát|Băng|geo:lava",
  "11|Động đất thường xảy ra do điều gì?|Các mảng kiến tạo dịch chuyển|Mưa lớn|Gió mạnh|Thủy triều|geo:earthquake",
  "9|Mùa nào ở Việt Nam thường nóng nhất?|Mùa hè|Mùa đông|Mùa xuân|Mùa thu|geo:summer",
  "12|Dòng hải lưu là gì?|Dòng nước biển chảy theo hướng ổn định|Sóng thần|Mưa trên biển|Thủy triều|geo:current",
  "12|Rừng mưa nhiệt đới thường nằm gần đường nào?|Xích đạo|Chí tuyến Bắc|Vòng cực|Kinh tuyến gốc|geo:rainforest",
  "10|Quốc gia nào có diện tích lớn nhất thế giới?|Nga|Canada|Trung Quốc|Hoa Kỳ|geo:russia",
  "11|Hồ nước ngọt lớn nhất thế giới theo diện tích là hồ nào?|Hồ Superior|Hồ Baikal|Hồ Victoria|Hồ Great Bear|geo:superior"};
 static final String[] TECH_FACTS={
  "7|Máy tính cần điện để làm gì?|Hoạt động|Ngủ|Ăn|Uống nước|tech:computer-power",
  "8|Bộ phận nào của máy tính dùng để gõ chữ?|Bàn phím|Màn hình|Loa|Chuột in|tech:keyboard",
  "8|Chuột máy tính dùng để làm gì?|Điều khiển con trỏ|In giấy|Phát nhạc|Sạc pin|tech:mouse",
  "9|Internet là gì?|Mạng kết nối các máy tính trên thế giới|Một trò chơi|Một loại pin|Một chương trình vẽ|tech:internet",
  "10|Mật khẩu mạnh nên có đặc điểm nào?|Dài, khó đoán, không dùng ngày sinh|Chỉ gồm 1234|Tên của bé|Giống nhau mọi tài khoản|tech:password",
  "10|Khi nhận tin nhắn lạ xin mật khẩu, bé nên làm gì?|Không trả lời và báo người lớn|Gửi mật khẩu ngay|Bấm mọi đường link|Chia sẻ cho bạn|tech:stranger-message",
  "9|Wi-Fi giúp thiết bị làm gì?|Kết nối mạng không dây|Sạc pin nhanh hơn|In tài liệu|Làm màn hình sáng hơn|tech:wifi",
  "11|CPU trong máy tính có vai trò gì?|Xử lý thông tin|Lưu ảnh vĩnh viễn|Hiển thị hình|Kết nối Wi-Fi|tech:cpu",
  "11|RAM là bộ nhớ có đặc điểm nào?|Lưu dữ liệu tạm thời khi máy chạy|Lưu dữ liệu vĩnh viễn|Chỉ lưu ảnh|Không cần điện|tech:ram",
  "10|Tệp tin được lưu lâu dài chủ yếu ở đâu?|Ổ cứng hoặc bộ nhớ lưu trữ|Màn hình|Bàn phím|Loa|tech:storage",
  "9|Nút nguồn trên điện thoại dùng để làm gì?|Bật hoặc tắt máy|Chụp ảnh|Tăng âm lượng|Mở đèn pin luôn|tech:power-button",
  "10|Mã QR thường chứa điều gì?|Thông tin như đường link|Điện|Âm thanh|Hình ảnh in sẵn|tech:qr",
  "11|Trí tuệ nhân tạo là gì?|Chương trình máy tính học từ dữ liệu để làm nhiệm vụ|Một loại robot bắt buộc có tay|Mạng xã hội|Phần cứng máy tính|tech:ai",
  "10|Robot cảm biến ánh sáng dùng bộ phận nào để nhận biết sáng tối?|Cảm biến ánh sáng|Bánh xe|Pin|Loa|tech:light-sensor",
  "12|Lập trình là gì?|Viết hướng dẫn để máy tính thực hiện|Vẽ tranh trên máy|Cài đặt Wi-Fi|Sửa màn hình|tech:programming",
  "12|Vòng lặp trong lập trình dùng để làm gì?|Lặp lại một việc nhiều lần|Tắt máy|Lưu mật khẩu|Tăng độ sáng|tech:loop",
  "11|Điều kiện nếu-thì trong lập trình dùng để làm gì?|Chọn hành động tùy tình huống|Lặp vô hạn|Xóa dữ liệu|Kết nối mạng|tech:condition",
  "9|Pin sạc lại được khác pin dùng một lần ở điểm nào?|Có thể nạp điện để dùng tiếp|Không cần điện|Luôn lớn hơn|Không bao giờ hết|tech:rechargeable",
  "10|Tấm pin mặt trời biến năng lượng nào thành điện?|Ánh sáng mặt trời|Gió|Nước|Âm thanh|tech:solar-panel",
  "10|Tuabin gió tạo điện nhờ điều gì?|Gió làm quay cánh quạt|Ánh sáng|Nhiệt từ đất|Sóng biển|tech:wind-turbine",
  "11|Vệ tinh nhân tạo bay quanh đâu?|Trái Đất|Mặt Trăng luôn|Mặt Trời luôn|Sao Hỏa|tech:satellite",
  "12|GPS giúp xác định điều gì?|Vị trí trên Trái Đất|Nhiệt độ|Tốc độ gió|Độ ẩm|tech:gps",
  "10|Sao lưu dữ liệu nghĩa là gì?|Tạo bản sao để phòng mất dữ liệu|Xóa dữ liệu cũ|Chia sẻ mật khẩu|Tắt máy tính|tech:backup",
  "11|Phần mềm độc hại có thể gây hại bằng cách nào?|Đánh cắp thông tin hoặc phá dữ liệu|Làm máy nhanh hơn|Sạc pin|Tăng bộ nhớ|tech:malware"};
 static final String[] LIFE_FACTS={
  "6|Trước khi ăn, bé nên làm gì?|Rửa tay sạch|Chạy nhảy|Xem điện thoại|Ngủ một giấc|life:wash-hands",
  "7|Đánh răng đúng cách giúp điều gì?|Ngăn sâu răng|Làm tóc dài|Tăng chiều cao ngay|Sáng mắt|life:brush",
  "7|Khi ho hoặc hắt hơi, bé nên làm gì?|Che miệng bằng khuỷu tay hoặc khăn|Ho vào mặt bạn|Không che|Chạy đi nơi khác|life:cough",
  "8|Uống đủ nước giúp cơ thể thế nào?|Hoạt động khỏe mạnh|Không cần ăn|Không cần ngủ|Mắt đổi màu|life:water",
  "8|Ngủ đủ giấc giúp bé điều gì?|Tỉnh táo và học tốt hơn|Không cần ăn sáng|Cao lên ngay|Không bao giờ mệt|life:sleep",
  "9|Bữa sáng có vai trò gì?|Cung cấp năng lượng đầu ngày|Thay thế giấc ngủ|Làm bé buồn ngủ|Không quan trọng|life:breakfast",
  "8|Khi làm bài tập khó, cách tốt là gì?|Đọc kỹ, chia nhỏ và thử từng bước|Bỏ ngay|Chép bài bạn|Đoán bừa|life:homework",
  "9|Quản lý thời gian tốt nghĩa là gì?|Sắp xếp việc quan trọng trước|Làm mọi việc cùng lúc|Chơi trước học sau luôn|Thức khuya làm bài|life:time",
  "8|Khi bạn buồn, bé nên làm gì?|Hỏi thăm và lắng nghe|Cười trêu bạn|Bỏ đi không nói|Kể cho mọi người|life:friend-sad",
  "9|Nói lời cảm ơn khi nào là phù hợp?|Khi được người khác giúp|Khi giận dữ|Khi muốn trêu bạn|Không bao giờ|life:thank-you",
  "9|Xin lỗi chân thành cần điều gì?|Nhận lỗi và sửa chữa|Đổ lỗi cho người khác|Cười cho qua|Giấu lỗi|life:apology",
  "10|Tiết kiệm tiền có ích gì?|Để dành cho việc cần thiết sau này|Mua mọi thứ ngay|Không cần học|Làm tiền tự tăng gấp đôi|life:saving",
  "10|Khi muốn mua một món đồ, bé nên cân nhắc điều gì?|Có thật sự cần không|Bạn có thích không|Quảng cáo có hay không|Màu có đẹp nhất không|life:buying",
  "9|Giữ phòng gọn gàng giúp điều gì?|Dễ tìm đồ và an toàn|Không cần học|Đồ tự sạch|Không bao giờ mất đồ|life:tidy",
  "10|Khi bị lạc ở nơi đông người, bé nên làm gì?|Đứng yên và nhờ nhân viên hoặc người lớn đáng tin giúp|Đi theo người lạ|Chạy thật xa|Giấu mình|life:lost",
  "9|Bé nên nhớ thông tin nào để liên lạc khi cần?|Số điện thoại của bố mẹ|Mật khẩu Wi-Fi nhà bạn|Ngày sinh của bạn|Số nhà hàng xóm|life:phone",
  "11|Đọc sách mỗi ngày giúp điều gì?|Mở rộng hiểu biết và vốn từ|Thay thế vận động|Không cần ngủ|Mắt khỏe hơn khi đọc tối|life:reading",
  "10|Tập thể dục đều đặn giúp điều gì?|Cơ thể khỏe và tinh thần tốt|Không cần ăn rau|Học thuộc mọi thứ|Không bao giờ ốm|life:exercise",
  "11|Khi tranh cãi với bạn, cách giải quyết tốt là gì?|Bình tĩnh nói rõ và lắng nghe|La hét thật to|Đánh bạn|Giận mãi không nói|life:conflict",
  "10|Làm việc nhà phù hợp với tuổi giúp bé điều gì?|Học trách nhiệm và tự lập|Không cần học|Được chơi điện thoại cả ngày|Tránh mọi việc khác|life:chores",
  "12|Mục tiêu tốt nên có đặc điểm nào?|Rõ ràng và có thể thực hiện từng bước|Thật mơ hồ|Không cần thời gian|Chỉ dựa vào may mắn|life:goal",
  "11|Khi gặp việc chưa biết làm, bé nên làm gì?|Hỏi người lớn hoặc tìm hướng dẫn an toàn|Tự thử việc nguy hiểm|Bỏ qua mọi việc|Giấu không nói|life:ask-help",
  "9|Ăn nhiều rau xanh giúp cơ thể nhận được gì?|Vitamin và chất xơ|Chỉ đường|Chỉ muối|Không có chất gì|life:vegetables",
  "10|Hạn chế đồ uống có đường giúp điều gì?|Bảo vệ răng và sức khỏe|Tăng năng lượng cả ngày|Ngủ ngon hơn luôn|Không cần đánh răng|life:sugar-drink"};
 static final String[] SAFETY_FACTS={
  "6|Khi qua đường, bé nên đi ở đâu?|Vạch dành cho người đi bộ|Giữa ngã tư|Sau xe tải|Nơi khuất tầm nhìn|safe:crosswalk",
  "7|Trước khi qua đường, bé cần làm gì?|Dừng lại, nhìn hai phía và lắng nghe|Chạy thật nhanh|Nhắm mắt đi|Đi lùi|safe:look-road",
  "7|Đội mũ bảo hiểm khi đi xe máy giúp điều gì?|Bảo vệ đầu khi va chạm|Làm mát tóc|Nghe nhạc rõ|Tránh mưa hoàn toàn|safe:helmet",
  "8|Khi ngồi trên ô tô, bé nên làm gì?|Thắt dây an toàn|Đứng lên ghế|Mở cửa khi xe chạy|Thò đầu ra cửa sổ|safe:seatbelt",
  "8|Bé không nên chạm vào ổ điện vì điều gì?|Có thể bị điện giật|Làm điện yếu đi|Làm nhà tối|Không có lý do|safe:electric",
  "9|Khi thấy dây điện rơi xuống đất, bé nên làm gì?|Tránh xa và báo người lớn|Chạm thử|Nhặt lên|Đổ nước vào|safe:fallen-wire",
  "8|Khi có cháy nhỏ và nhiều khói, bé nên làm gì?|Thoát ra ngoài và gọi người lớn hoặc cứu hỏa|Nấp trong tủ|Mở cửa sổ đứng xem|Mang đồ chơi theo|safe:fire",
  "9|Số điện thoại cứu hỏa ở Việt Nam là số nào?|114|113|115|111|safe:fire-number",
  "9|Số điện thoại cấp cứu y tế ở Việt Nam là số nào?|115|114|113|112|safe:ambulance-number",
  "9|Số điện thoại cảnh sát ở Việt Nam là số nào?|113|114|115|111|safe:police-number",
  "10|Khi bơi, bé nên bơi ở đâu?|Nơi có người lớn trông và khu vực an toàn|Nơi nước sâu không người|Sông chảy xiết|Ao lạ|safe:swim",
  "9|Trước khi xuống hồ bơi, bé nên làm gì?|Khởi động và kiểm tra độ sâu|Nhảy ngay chỗ sâu|Ăn thật no rồi nhảy|Chạy quanh hồ ướt|safe:pool-start",
  "10|Người lạ rủ bé đi theo, bé nên làm gì?|Từ chối và báo người lớn tin cậy|Đi theo nếu có quà|Giữ bí mật|Đi một đoạn ngắn|safe:stranger",
  "10|Bé không nên chia sẻ thông tin nào trên mạng?|Địa chỉ nhà và trường học|Màu yêu thích|Tên một bài hát|Loại quả yêu thích|safe:privacy",
  "11|Khi bị bắt nạt trên mạng, bé nên làm gì?|Lưu bằng chứng và báo người lớn|Trả đũa bằng lời xấu|Xóa hết và im lặng|Chia sẻ mật khẩu|safe:cyberbully",
  "8|Dao kéo sắc nên được cầm thế nào?|Cẩn thận, mũi hướng xuống và đưa cán cho người nhận|Vung qua lại|Chạy khi đang cầm|Giấu trong túi áo|safe:knife",
  "9|Khi bị đứt tay chảy máu nhẹ, bước đầu nên làm gì?|Rửa sạch và ấn khăn sạch cầm máu|Đổ đất vào|Chạy nhảy|Không báo ai|safe:cut",
  "10|Khi bị bỏng nhẹ, bé nên làm gì trước?|Làm mát bằng nước sạch mát và báo người lớn|Bôi kem đánh răng|Chườm đá trực tiếp lâu|Chọc vỡ bóng nước|safe:burn",
  "11|Khi có sấm sét, nơi nào an toàn hơn?|Trong nhà, tránh xa cửa sổ|Dưới cây cao|Ngoài đồng trống|Trong hồ bơi|safe:lightning",
  "10|Khi động đất, hành động an toàn trong nhà là gì?|Chui dưới bàn chắc và che đầu|Chạy ra ban công|Đứng cạnh tủ kính|Dùng thang máy|safe:earthquake-action",
  "9|Thuốc chỉ nên uống khi nào?|Khi người lớn hoặc bác sĩ hướng dẫn|Khi thấy màu đẹp|Khi bạn rủ|Khi đói|safe:medicine",
  "10|Hóa chất tẩy rửa nên để ở đâu?|Nơi bé không tự lấy được|Cạnh thức ăn|Trong bình nước uống|Trên giường|safe:chemicals",
  "11|Khi đi xe đạp, bé nên đi phía nào của đường ở Việt Nam?|Bên phải|Bên trái|Giữa đường|Ngược chiều|safe:bike-side",
  "12|Khi gặp tai nạn giao thông, điều quan trọng đầu tiên là gì?|Đảm bảo an toàn và gọi người lớn hoặc cấp cứu|Chụp ảnh đăng mạng|Kéo người bị thương đi ngay|Đứng giữa đường xem|safe:accident"};
 static final String[] ENV_FACTS={
  "7|Bỏ rác đúng nơi giúp điều gì?|Giữ môi trường sạch|Làm rác biến mất ngay|Tăng ô nhiễm|Làm cây chết|env:litter",
  "8|Chai nhựa đã dùng nên được xử lý thế nào nếu có thể?|Tái chế|Đốt trong sân|Ném xuống sông|Chôn cạnh cây|env:plastic-recycle",
  "8|Trồng cây xanh giúp điều gì?|Tạo bóng mát và hấp thụ cacbonic|Làm không khí bẩn hơn|Ngăn mọi cơn mưa|Làm đất khô ngay|env:plant-tree",
  "9|Tiết kiệm nước có thể làm bằng cách nào?|Khóa vòi khi đánh răng|Để vòi chảy cả ngày|Tắm thật lâu|Đổ nước sạch đi|env:save-water",
  "9|Tắt đèn khi ra khỏi phòng giúp điều gì?|Tiết kiệm điện|Làm phòng sáng hơn|Tăng hóa đơn điện|Làm hỏng đèn ngay|env:save-electric",
  "10|Rác hữu cơ gồm loại nào?|Vỏ trái cây và thức ăn thừa|Chai thủy tinh|Pin cũ|Túi nhựa|env:organic",
  "10|Pin cũ cần xử lý đặc biệt vì điều gì?|Chứa chất độc hại|Rất nặng|Có màu đẹp|Dễ cháy như giấy|env:battery-waste",
  "11|Khí nhà kính tăng nhiều có thể gây điều gì?|Trái Đất nóng lên|Mùa đông biến mất ngay|Mưa ngừng hẳn|Biển cạn ngay|env:greenhouse",
  "10|Rừng ngập mặn ven biển giúp điều gì?|Chắn sóng và là nơi sống của nhiều loài|Làm biển mặn hơn|Ngăn mọi cơn bão tuyệt đối|Làm cát biến mất|env:mangrove",
  "11|Đa dạng sinh học nghĩa là gì?|Sự phong phú của các loài sống|Chỉ có một loài|Không có động vật|Chỉ trồng một loại cây|env:biodiversity",
  "9|Bảo vệ động vật hoang dã có thể làm bằng cách nào?|Không mua sản phẩm từ động vật quý hiếm|Săn bắt để nuôi|Phá tổ chim|Thả rác vào rừng|env:wildlife",
  "10|Năng lượng tái tạo gồm nguồn nào?|Mặt trời và gió|Than đá|Dầu mỏ|Khí đốt hóa thạch|env:renewable",
  "11|Đốt than và dầu mỏ thải ra khí nào gây nóng lên toàn cầu?|Cacbonic|Ôxi|Nitơ|Hơi nước tinh khiết|env:co2-fossil",
  "9|Túi vải dùng nhiều lần tốt hơn túi nhựa dùng một lần vì điều gì?|Giảm rác nhựa|Đẹp hơn luôn|Nhẹ hơn luôn|Không cần giặt|env:cloth-bag",
  "10|Phân loại rác giúp điều gì?|Tái chế và xử lý dễ hơn|Rác tự biến mất|Không cần xe rác|Làm rác thơm hơn|env:sort-waste",
  "11|Ô nhiễm không khí có thể gây hại cho bộ phận nào?|Phổi|Tóc|Móng tay|Răng sữa|env:air-pollution",
  "10|Nước thải chưa xử lý đổ ra sông gây điều gì?|Ô nhiễm nước và hại sinh vật|Làm cá lớn nhanh|Làm sông sạch hơn|Tăng ôxi cho cá|env:wastewater",
  "12|Hiệu ứng đảo nhiệt đô thị là gì?|Thành phố nóng hơn vùng xung quanh|Đảo nổi trên biển|Mùa hè không có mưa|Nhà cao tầng chắn gió hoàn toàn|env:heat-island",
  "11|Giữ đất không bị xói mòn có thể nhờ điều gì?|Trồng cây phủ đất|Chặt hết cây|Đào rãnh sâu|Đốt cỏ|env:erosion",
  "10|San hô cần môi trường nước thế nào để sống khỏe?|Sạch và ấm vừa phải|Đục và nhiều rác|Lạnh đóng băng|Không có ánh sáng|env:coral",
  "12|Dấu chân cacbon là gì?|Lượng khí nhà kính do hoạt động tạo ra|Dấu chân trên than|Kích thước bàn chân|Màu của khói|env:carbon-footprint",
  "9|Đi bộ hoặc đi xe đạp quãng ngắn giúp điều gì?|Giảm khí thải và rèn sức khỏe|Tăng ô nhiễm|Làm đường bẩn hơn|Không có ích gì|env:walk-bike",
  "11|Cháy rừng gây hại lớn vì điều gì?|Phá hủy nơi sống và thải khói độc|Làm rừng xanh hơn ngay|Tạo thêm động vật|Làm mưa nhiều hơn|env:forest-fire",
  "10|Giữ nguồn nước sạch có thể làm bằng cách nào?|Không đổ dầu và hóa chất xuống cống|Ném rác xuống hồ|Rửa xe cạnh sông|Đổ sơn xuống đất|env:clean-water"};
 static final String[] ART_FACTS={
  "6|Pha màu xanh dương với màu vàng thường được màu gì?|Xanh lá|Tím|Cam|Đen|art:blue-yellow",
  "7|Ba màu cơ bản trong hội họa truyền thống là gì?|Đỏ, xanh dương, vàng|Đen, trắng, xám|Hồng, tím, cam|Nâu, xanh lá, trắng|art:primary",
  "8|Nhạc cụ nào có phím đen và trắng?|Đàn piano|Đàn guitar|Trống|Kèn trumpet|art:piano",
  "8|Đàn guitar tạo âm thanh chủ yếu nhờ bộ phận nào rung?|Dây đàn|Thân đàn đứng yên|Phím đàn|Dây đeo|art:guitar-string",
  "9|Nhịp trong âm nhạc là gì?|Sự lặp lại đều đặn của phách|Độ cao của nốt|Màu của nhạc cụ|Lời bài hát|art:rhythm",
  "9|Nốt nhạc càng ở vị trí cao trên khuông thường có âm thế nào?|Cao hơn|Thấp hơn|Nhỏ hơn|Không có âm|art:note-pitch",
  "10|Tranh phong cảnh thường vẽ điều gì?|Thiên nhiên và cảnh vật|Chỉ chân dung người|Chỉ đồ vật|Chỉ chữ viết|art:landscape",
  "10|Tranh chân dung tập trung vào điều gì?|Khuôn mặt hoặc hình dáng con người|Cảnh biển|Động vật|Kiến trúc|art:portrait",
  "9|Điêu khắc là nghệ thuật tạo tác phẩm bằng cách nào?|Tạo hình khối ba chiều|Viết thơ|Hát|Chụp ảnh|art:sculpture",
  "11|Màu nóng thường gồm nhóm màu nào?|Đỏ, cam, vàng|Xanh dương, tím, xanh lá|Đen, trắng, xám|Nâu, be, hồng nhạt|art:warm-colors",
  "11|Màu lạnh thường gồm nhóm màu nào?|Xanh dương, xanh lá, tím|Đỏ, cam, vàng|Đen, nâu, đỏ|Trắng, vàng, hồng|art:cool-colors",
  "10|Đường nét trong tranh dùng để làm gì?|Tạo hình và hướng mắt người xem|Chỉ để trang trí giấy|Thay thế màu sắc|Làm tranh nặng hơn|art:line",
  "12|Phối cảnh trong tranh giúp thể hiện điều gì?|Chiều sâu và khoảng cách|Âm thanh|Mùi hương|Nhiệt độ|art:perspective",
  "9|Múa dân gian thường gắn với điều gì?|Văn hóa và lễ hội của cộng đồng|Chỉ thể thao thi đấu|Khoa học máy tính|Nấu ăn|art:folk-dance",
  "10|Nhạc cụ truyền thống Việt Nam có một dây là đàn nào?|Đàn bầu|Đàn tranh|Đàn tỳ bà|Đàn nhị|art:dan-bau",
  "10|Đàn tranh có đặc điểm nào?|Nhiều dây căng trên hộp đàn dài|Một dây duy nhất|Phím đen trắng|Thổi bằng hơi|art:dan-tranh",
  "11|Kịch nói khác múa ở điểm chính nào?|Diễn viên dùng lời thoại để kể chuyện|Không có sân khấu|Chỉ dùng nhạc cụ|Không có nhân vật|art:theatre",
  "9|Chụp ảnh cần yếu tố nào để ảnh rõ?|Ánh sáng đủ và giữ máy ổn định|Chạy khi chụp|Che ống kính|Tắt màn hình|art:photo",
  "12|Bố cục một phần ba trong nhiếp ảnh giúp điều gì?|Đặt chủ thể lệch tâm tạo cân bằng|Chia ảnh thành ba màu|Cắt ảnh thành ba mảnh|Tăng độ sáng gấp ba|art:rule-thirds",
  "11|Thơ lục bát có cặp câu với số tiếng nào?|6 và 8|5 và 7|4 và 6|7 và 9|art:luc-bat",
  "10|Truyện cổ tích thường có đặc điểm nào?|Yếu tố kỳ ảo và bài học|Chỉ số liệu khoa học|Không có nhân vật|Chỉ hướng dẫn nấu ăn|art:fairy-tale",
  "12|Kiến trúc là nghệ thuật và kỹ thuật về điều gì?|Thiết kế công trình xây dựng|Vẽ tranh sơn dầu|Sáng tác nhạc|May trang phục|art:architecture",
  "9|Màu trắng pha với màu đỏ được màu gì?|Hồng|Tím|Cam|Nâu|art:white-red",
  "11|Hòa âm trong âm nhạc là gì?|Nhiều âm vang cùng lúc hài hòa|Một âm duy nhất|Tiếng ồn lớn|Khoảng lặng|art:harmony"};
 static final String[] SPORT_FACTS={
  "6|Môn bóng đá, mỗi đội trên sân thường có bao nhiêu cầu thủ?|11|9|7|5|sport:football-players",
  "7|Trong bóng đá, dùng bộ phận nào là phạm luật với cầu thủ thường?|Tay chạm bóng|Chân đá bóng|Đầu đánh bóng|Ngực đỡ bóng|sport:football-hand",
  "8|Môn bơi nào úp mặt xuống nước và quạt tay luân phiên?|Bơi sải|Bơi ngửa|Bơi ếch|Bơi bướm|sport:freestyle",
  "8|Trước khi tập thể thao, bé nên làm gì?|Khởi động|Ăn thật no|Ngủ ngay|Uống nước ngọt có ga nhiều|sport:warm-up",
  "9|Thế vận hội Olympic mùa hè tổ chức bao nhiêu năm một lần?|4 năm|2 năm|3 năm|5 năm|sport:olympics-cycle",
  "9|Môn thể thao nào dùng vợt và quả cầu lông?|Cầu lông|Bóng bàn|Quần vợt|Bóng chuyền|sport:badminton",
  "10|Trong bóng rổ, ném bóng vào rổ từ ngoài vạch ba điểm được mấy điểm?|3 điểm|2 điểm|1 điểm|4 điểm|sport:basketball-three",
  "10|Chạy marathon có cự ly khoảng bao nhiêu?|42 km|10 km|21 km|100 km|sport:marathon",
  "9|Võ thuật giúp rèn luyện điều gì ngoài sức mạnh?|Kỷ luật và tự kiểm soát|Đánh nhau với bạn|Bỏ học|Thức khuya|sport:martial",
  "11|Cơ bắp cần điều gì để phục hồi sau tập luyện?|Nghỉ ngơi và dinh dưỡng|Tập liên tục không nghỉ|Không uống nước|Thức khuya|sport:recovery",
  "10|Khi tập thể thao ra mồ hôi nhiều, bé cần làm gì?|Uống nước bù lại|Nhịn uống|Mặc áo thật dày|Ăn nhiều muối|sport:hydration",
  "11|Nhịp tim tăng khi vận động vì điều gì?|Cơ thể cần nhiều ôxi hơn|Tim mệt và dừng|Máu biến mất|Phổi ngừng hoạt động|sport:heart-rate",
  "9|Môn cờ vua rèn luyện chủ yếu điều gì?|Tư duy chiến lược|Sức bền chạy|Khả năng bơi|Độ dẻo|sport:chess",
  "10|Trong bóng chuyền, mỗi đội trên sân có bao nhiêu người?|6|5|7|11|sport:volleyball-players",
  "11|Điền kinh gồm nhóm môn nào?|Chạy, nhảy, ném|Bơi, lặn, chèo|Đá bóng, ném bóng|Cờ, bài, xúc xắc|sport:athletics",
  "9|Đi xe đạp đội mũ bảo hiểm giúp điều gì?|Bảo vệ đầu khi ngã|Đi nhanh hơn|Tránh mưa hoàn toàn|Nghe nhạc rõ|sport:bike-helmet",
  "12|Fair play trong thể thao nghĩa là gì?|Chơi công bằng và tôn trọng đối thủ|Thắng bằng mọi giá|Giấu lỗi của mình|Trêu đối thủ|sport:fair-play",
  "10|Yoga giúp cơ thể điều gì?|Dẻo dai và thư giãn|Cao lên ngay|Không cần ngủ|Mắt sáng hơn|sport:yoga",
  "11|Khi bị chuột rút khi tập, bé nên làm gì?|Dừng lại, giãn cơ nhẹ và báo người lớn|Tập mạnh hơn|Nhảy liên tục|Không uống nước|sport:cramp",
  "9|Môn thể thao nào thi đấu trên băng với giày có lưỡi thép?|Trượt băng|Bơi lội|Đua xe đạp|Leo núi|sport:ice-skating",
  "12|Chỉ số BMI dùng để ước lượng điều gì?|Mức cân nặng so với chiều cao|Tốc độ chạy|Sức mạnh tay|Độ dẻo|sport:bmi",
  "10|Tập luyện đều đặn mỗi ngày tốt hơn tập quá sức một lần vì điều gì?|Cơ thể thích nghi an toàn|Không cần nghỉ|Không cần ăn|Luôn thắng thi đấu|sport:regular-exercise",
  "11|Trong bơi lội, kỹ thuật thở đúng giúp điều gì?|Giữ sức và bơi bền hơn|Chìm nhanh hơn|Không cần quạt tay|Nước ấm hơn|sport:swim-breath",
  "9|Trọng tài trong thi đấu có vai trò gì?|Điều hành và đảm bảo luật chơi|Chơi thay cầu thủ|Cổ vũ một đội|Bán vé|sport:referee"};
 static final String[] LOGIC_FACTS={
  "7|Dãy 2, 4, 6, 8, số tiếp theo là số nào?|10|9|11|12|logic:even-seq",
  "8|Dãy 5, 10, 15, 20, số tiếp theo là số nào?|25|22|24|30|logic:five-seq",
  "8|Nếu hôm nay là thứ Hai, ngày mai là thứ mấy?|Thứ Ba|Chủ nhật|Thứ Tư|Thứ Sáu|logic:tomorrow",
  "9|Một hình vuông có bao nhiêu cạnh bằng nhau?|4|2|3|1|logic:square-sides",
  "9|Số nào là số lẻ?|7|8|10|12|logic:odd",
  "10|Dãy 1, 4, 9, 16, số tiếp theo là số nào?|25|20|24|32|logic:squares",
  "10|Nếu mọi con mèo đều là động vật, và Miu là mèo, thì Miu là gì?|Động vật|Thực vật|Đồ vật|Không biết|logic:syllogism-cat",
  "11|Ba bạn xếp hàng, An đứng trước Bình, Bình đứng trước Chi. Ai đứng cuối?|Chi|An|Bình|Không xác định|logic:queue",
  "11|Số tiếp theo của dãy 3, 6, 12, 24 là số nào?|48|36|30|42|logic:double-seq",
  "10|Một tá bút chì có bao nhiêu chiếc?|12|10|6|24|logic:dozen",
  "9|Hình nào có ba cạnh?|Hình tam giác|Hình vuông|Hình tròn|Hình chữ nhật|logic:triangle",
  "11|Nếu 5 máy làm 5 sản phẩm trong 5 phút, 10 máy làm 10 sản phẩm trong bao lâu nếu cùng tốc độ?|5 phút|10 phút|2 phút|50 phút|logic:machines",
  "12|Dãy 2, 3, 5, 8, 13, số tiếp theo là số nào?|21|18|20|26|logic:fibonacci",
  "10|Chữ cái tiếp theo trong dãy A, C, E, G là chữ nào?|I|H|J|F|logic:letters",
  "11|Một hình chữ nhật có 4 góc, cắt bỏ một góc bằng đường thẳng thì hình mới có thể có mấy góc?|5|3|4|6|logic:cut-corner",
  "9|Nếu một tuần có 7 ngày, hai tuần có bao nhiêu ngày?|14|12|10|21|logic:two-weeks",
  "12|Số nào vừa chia hết cho 2 vừa chia hết cho 3?|18|14|15|20|logic:divisible-2-3",
  "11|Trong một cuộc đua, bé vượt người thứ hai thì bé đang ở vị trí nào?|Thứ hai|Thứ nhất|Thứ ba|Cuối cùng|logic:race",
  "10|Đồng hồ chỉ 3 giờ, kim giờ và kim phút tạo góc bao nhiêu độ?|90 độ|45 độ|180 độ|30 độ|logic:clock-angle",
  "12|Dãy 100, 90, 81, 73, số tiếp theo theo quy luật giảm dần 10, 9, 8 là số nào?|66|65|64|63|logic:decrease-seq",
  "9|Vật nào khác loại với táo, chuối, cam?|Cà rốt|Nho|Xoài|Lê|logic:odd-one-fruit",
  "11|Nếu A lớn hơn B và B lớn hơn C, ai nhỏ nhất?|C|A|B|Bằng nhau|logic:compare-abc",
  "12|Một chiếc bánh cắt thành 8 phần bằng nhau, ăn 3 phần thì còn mấy phần?|5|3|8|4|logic:cake-parts",
  "10|Mẫu hình tròn, vuông, tròn, vuông, hình tiếp theo là gì?|Tròn|Vuông|Tam giác|Chữ nhật|logic:pattern-shape"};

 static final String[] SCIENCE_FACTS={
  "6|Nước ở thể rắn được gọi là gì?|Nước đá|Hơi nước|Mưa|Sương|khtn:ice",
  "6|Mặt Trời mọc ở hướng nào?|Đông|Tây|Nam|Bắc|khtn:sunrise",
  "7|Cây cần gì để quang hợp?|Ánh sáng, nước và khí cacbonic|Chỉ đất|Chỉ gió|Chỉ bóng tối|khtn:photosynthesis-needs",
  "7|Nam châm hút vật nào mạnh nhất?|Sắt|Gỗ|Nhựa|Giấy|khtn:magnet-iron",
  "7|Con người cần hít khí nào để sống?|Oxy|Cacbonic|Nitơ nguyên chất|Heli|khtn:oxygen",
  "8|Nước bay hơi nhanh hơn khi nào?|Khi trời nóng và có gió|Khi trời lạnh|Khi bị đậy kín|Khi để trong tủ lạnh|khtn:evaporation",
  "8|Âm thanh truyền qua môi trường nào?|Không khí, nước và chất rắn|Chỉ chân không|Chỉ ánh sáng|Không truyền được|khtn:sound-medium",
  "8|Trái Đất quay quanh trục tạo ra điều gì?|Ngày và đêm|Bốn mùa|Thủy triều|Mưa|khtn:day-night",
  "9|Chất nào tan tốt trong nước?|Muối|Cát|Dầu ăn|Sỏi|khtn:dissolve",
  "9|Động vật ăn thực vật được gọi là gì?|Động vật ăn cỏ|Động vật ăn thịt|Động vật ăn tạp|Động vật ký sinh|khtn:herbivore",
  "9|Mưa hình thành chủ yếu từ quá trình nào?|Hơi nước ngưng tụ thành mây rồi rơi xuống|Nước biển sôi|Gió tạo ra nước|Cây thải nước|khtn:rain",
  "10|Nguyên nhân chính gây thủy triều là gì?|Lực hấp dẫn của Mặt Trăng|Lực gió|Ánh sáng Mặt Trời|Sóng biển|khtn:tide",
  "10|Trong chuỗi thức ăn, cây xanh là gì?|Sinh vật sản xuất|Sinh vật tiêu thụ bậc cao|Sinh vật phân giải|Động vật ăn thịt|khtn:producer",
  "10|Khí nào chiếm phần lớn không khí?|Nitơ|Oxy|Cacbonic|Hơi nước|khtn:air-nitrogen",
  "11|Đơn vị đo lực là gì?|Newton|Joule|Watt|Pascal|khtn:force-unit",
  "11|Tế bào là gì?|Đơn vị cấu tạo cơ bản của cơ thể sống|Một loại xương|Một cơ quan lớn|Một loại vi khuẩn|khtn:cell",
  "11|Vì sao bầu trời ban ngày có màu xanh?|Không khí tán xạ ánh sáng xanh mạnh hơn|Biển phản chiếu lên trời|Mây có màu xanh|Mặt Trời màu xanh|khtn:blue-sky",
  "12|Hệ sinh thái gồm những gì?|Sinh vật và môi trường sống của chúng|Chỉ động vật|Chỉ cây xanh|Chỉ đất và nước|khtn:ecosystem",
  "12|Luật lệ trong xã hội có vai trò gì?|Giữ trật tự và bảo vệ quyền của mọi người|Chỉ để phạt trẻ em|Thay thế gia đình|Làm mọi người giống nhau|khxh:law-role",
  "12|Tiền tệ giúp xã hội điều gì?|Trao đổi hàng hóa và dịch vụ thuận tiện|Tạo ra thức ăn|Thay thế lao động|Đo thời gian|khxh:money",
  "13|Dân số tăng nhanh gây áp lực lớn nhất lên điều gì?|Nhà ở, việc làm và tài nguyên|Màu của bầu trời|Tốc độ quay Trái Đất|Số mùa trong năm|khxh:population",
  "13|Văn hóa của một cộng đồng gồm điều gì?|Ngôn ngữ, phong tục, nghệ thuật và lối sống|Chỉ quần áo|Chỉ nhà cửa|Chỉ tiền bạc|khxh:culture",
  "14|Biến đổi khí hậu chủ yếu do điều gì gây ra?|Khí nhà kính tăng từ hoạt động con người|Trái Đất ngừng quay|Mặt Trăng xa dần|Cây xanh quang hợp|khtn:climate-change",
  "14|Nguồn năng lượng tái tạo là nguồn nào?|Năng lượng mặt trời|Than đá|Dầu mỏ|Khí đốt hóa thạch|khtn:renewable"};
 static final String[] FOOTBALL_FACTS={
  "6|Một đội bóng đá trên sân có bao nhiêu cầu thủ?|11|9|10|12|football:team-size",
  "6|Cầu thủ dùng bộ phận nào chủ yếu để đá bóng?|Chân|Tay|Đầu gối|Khuỷu tay|football:feet",
  "7|Ai là người được dùng tay bắt bóng trong vòng cấm của đội mình?|Thủ môn|Tiền đạo|Hậu vệ biên|Trọng tài|football:goalkeeper",
  "7|Một trận bóng đá chính thức thường gồm mấy hiệp?|2 hiệp|1 hiệp|3 hiệp|4 hiệp|football:halves",
  "7|Mỗi hiệp bóng đá chính thức thường dài bao nhiêu phút?|45 phút|30 phút|60 phút|90 phút|football:half-length",
  "8|Thẻ đỏ trong bóng đá có nghĩa gì?|Cầu thủ bị truất quyền thi đấu|Đội được phạt đền|Trận đấu kết thúc|Cầu thủ được nghỉ 5 phút|football:red-card",
  "8|Thẻ vàng dùng để làm gì?|Cảnh cáo cầu thủ|Thưởng cho cầu thủ|Đổi người|Kết thúc hiệp|football:yellow-card",
  "8|Phạt đền được thực hiện từ khoảng cách nào?|11 mét|9 mét|16 mét|7 mét|football:penalty-distance",
  "9|Việt vị xảy ra khi nào?|Cầu thủ nhận bóng ở vị trí bị luật cấm khi đồng đội chuyền|Bóng ra ngoài biên|Thủ môn bắt bóng|Cầu thủ đá phạt góc|football:offside",
  "9|Khi bóng chạm tay cầu thủ tấn công rồi vào lưới, bàn thắng thường thế nào?|Không được công nhận|Luôn được công nhận|Tính 2 bàn|Đá lại từ đầu|football:handball-goal",
  "9|Vòng tròn giữa sân dùng để làm gì?|Giữ khoảng cách khi giao bóng|Chỗ thủ môn đứng|Chỗ đá phạt đền|Chỗ thay người|football:center-circle",
  "10|Giải vô địch bóng đá thế giới của các đội tuyển quốc gia tên là gì?|FIFA World Cup|Champions League|Premier League|SEA Games|football:world-cup",
  "10|World Cup nam thường tổ chức mấy năm một lần?|4 năm|2 năm|3 năm|5 năm|football:world-cup-cycle",
  "10|Cầu thủ ghi 3 bàn trong một trận được gọi là gì?|Lập hat-trick|Lập cú đúp|Giữ sạch lưới|Kiến tạo|football:hat-trick",
  "11|Kiến tạo là gì?|Đường chuyền trực tiếp dẫn tới bàn thắng|Cú sút vào cột dọc|Pha cản phá của thủ môn|Lần thay người|football:assist",
  "11|Giữ sạch lưới nghĩa là gì?|Không để đối thủ ghi bàn|Không phạm lỗi|Không thay người|Không sút ra ngoài|football:clean-sheet",
  "11|Hàng phòng ngự thường gồm những vị trí nào?|Hậu vệ và thủ môn|Tiền đạo cắm|Tiền vệ cánh|Chỉ đội trưởng|football:defense",
  "12|VAR trong bóng đá dùng để làm gì?|Hỗ trợ trọng tài xem lại tình huống bằng video|Đếm số khán giả|Đo tốc độ cầu thủ|Chọn đội giao bóng|football:var",
  "12|Nếu hai đội hòa sau hiệp phụ ở trận loại trực tiếp, thường phân định bằng gì?|Loạt sút luân lưu|Đá phạt góc|Bốc thăm|Đội ít thẻ thắng ngay|football:shootout",
  "12|Chiến thuật pressing cao nghĩa là gì?|Áp sát giành bóng ngay gần khung thành đối thủ|Lùi toàn đội về sân nhà|Chỉ đá bóng dài|Giữ bóng ở góc sân|football:pressing",
  "13|Tiền vệ phòng ngự có nhiệm vụ chính nào?|Bảo vệ hàng thủ và thu hồi bóng|Chỉ ghi bàn|Bắt bóng bằng tay|Đá phạt góc|football:defensive-mid",
  "13|Đội hình 4-4-2 nghĩa là gì?|4 hậu vệ, 4 tiền vệ, 2 tiền đạo|4 thủ môn, 4 hậu vệ, 2 tiền đạo|4 tiền đạo, 4 thủ môn, 2 hậu vệ|Tổng cộng 4 cầu thủ|football:formation-442",
  "14|Luật thay người hiện đại ở nhiều giải cho phép tối đa mấy cầu thủ vào sân?|5|2|3|7|football:substitutions",
  "14|Bàn thắng được công nhận khi nào?|Toàn bộ bóng vượt qua vạch vôi khung thành hợp lệ|Bóng chạm xà ngang|Cầu thủ sút mạnh|Khán giả hô vào|football:goal-line"};
 static final String[] IQ_FACTS={
  "6|Dãy hình: ○ △ ○ △ ○, hình tiếp theo là gì?|△|○|□|☆|iq:pattern-circle-tri|Hai hình tròn và tam giác luân phiên nhau.",
  "6|Số nào lớn nhất trong các số 4, 9, 6, 7?|9|4|6|7|iq:largest-9|9 lớn hơn 4, 6 và 7.",
  "6|Vật nào khác loại: ghế, bàn, tủ, con mèo?|Con mèo|Ghế|Bàn|Tủ|iq:odd-cat|Ghế, bàn, tủ là đồ vật, con mèo là động vật.",
  "7|Dãy 1, 3, 5, 7, số tiếp theo là số nào?|9|8|10|11|iq:odd-seq|Các số lẻ tăng thêm 2 mỗi lần.",
  "7|Chim bay trên trời, cá bơi ở đâu?|Dưới nước|Trên cây|Trong hang|Trên núi|iq:analogy-fish|Cá sống và bơi dưới nước.",
  "7|Nếu có 3 quả táo, ăn 1 quả, còn mấy quả?|2 quả|1 quả|3 quả|4 quả|iq:apple-minus|3 trừ 1 bằng 2.",
  "8|Dãy 10, 9, 7, 4, số tiếp theo theo quy luật giảm 1, 2, 3 là số nào?|0|1|2|3|iq:decrease-123|Số giảm lần lượt 1, 2, 3 rồi 4 nên 4 trừ 4 bằng 0.",
  "8|Từ nào cùng nhóm với chó, mèo, thỏ?|Con gà|Cái bàn|Quyển sách|Chiếc xe|iq:animal-group|Chó, mèo, thỏ và gà đều là động vật.",
  "8|Một hình tam giác có 3 cạnh, hai hình tam giác rời nhau có tổng mấy cạnh?|6 cạnh|3 cạnh|5 cạnh|9 cạnh|iq:two-triangles|Mỗi hình có 3 cạnh, hai hình có 6 cạnh.",
  "8|Chữ cái nào đứng ngay sau chữ M trong bảng chữ cái tiếng Anh?|N|L|O|P|iq:after-m|Thứ tự là L, M, N, O.",
  "9|Dãy 2, 6, 18, 54, số tiếp theo là số nào?|162|108|72|60|iq:times3-seq|Mỗi số gấp 3 lần số trước, 54 nhân 3 bằng 162.",
  "9|Nếu hôm nay là thứ Sáu, 3 ngày nữa là thứ mấy?|Thứ Hai|Chủ nhật|Thứ Bảy|Thứ Ba|iq:friday-plus3|Thứ Bảy là 1 ngày, Chủ nhật 2 ngày, thứ Hai 3 ngày.",
  "9|Sách để đọc, bút để làm gì?|Để viết|Để ăn|Để mặc|Để ngủ|iq:analogy-pen|Bút là dụng cụ dùng để viết.",
  "9|Số nào không chia hết cho 5?|23|15|20|35|iq:not-div5|23 không kết thúc bằng 0 hoặc 5.",
  "10|Dãy 1, 2, 4, 7, 11, số tiếp theo là số nào?|16|14|15|18|iq:plus1234|Số tăng lần lượt 1, 2, 3, 4 rồi 5.",
  "10|Nếu tất cả học sinh lớp A đều đeo khăn quàng, và Lan học lớp A, thì Lan thế nào?|Đeo khăn quàng|Không đeo khăn quàng|Là giáo viên|Chưa biết lớp|iq:syllogism-scarf|Lan thuộc lớp A nên cũng đeo khăn quàng như mọi bạn trong lớp.",
  "10|Một chiếc đồng hồ chỉ 6 giờ đúng, hai kim tạo thành góc thế nào?|Thẳng hàng ngược nhau|Vuông góc|Trùng nhau|Góc nhọn nhỏ|iq:clock-6|Kim phút chỉ 12, kim giờ chỉ 6 nên hai kim đối nhau.",
  "10|Từ nào khác loại: vui, buồn, giận, cái ghế?|Cái ghế|Vui|Buồn|Giận|iq:odd-emotion|Vui, buồn, giận là cảm xúc, cái ghế là đồ vật.",
  "11|Dãy 3, 5, 9, 17, số tiếp theo là số nào?|33|25|27|31|iq:double-minus1|Mỗi số bằng số trước nhân 2 trừ 1.",
  "11|An cao hơn Bình, Chi thấp hơn Bình. Ai cao nhất?|An|Bình|Chi|Bằng nhau|iq:height-compare|An cao hơn Bình và Bình cao hơn Chi.",
  "11|Một hình vuông gấp đôi theo đường chéo sẽ tạo thành hình gì?|Hình tam giác|Hình tròn|Hình chữ nhật dài|Hình thang|iq:fold-square|Đường chéo chia hình vuông thành hai hình tam giác bằng nhau.",
  "11|Số tiếp theo của dãy 81, 27, 9, 3 là số nào?|1|0|2|6|iq:divide3-seq|Mỗi số bằng số trước chia cho 3.",
  "12|Nếu 4 người làm xong một việc trong 6 giờ với cùng tốc độ, 8 người làm việc đó trong bao lâu?|3 giờ|6 giờ|12 giờ|2 giờ|iq:workers|Số người gấp đôi thì thời gian giảm một nửa.",
  "12|Dãy chữ A, B, D, G, K, chữ tiếp theo là chữ nào?|P|L|M|O|iq:letter-jumps|Khoảng cách tăng dần 1, 2, 3, 4 rồi 5 chữ cái.",
  "12|Một khối lập phương có bao nhiêu mặt?|6 mặt|4 mặt|8 mặt|12 mặt|iq:cube-faces|Khối lập phương có 6 mặt hình vuông.",
  "12|Số nào là số nguyên tố?|29|27|33|39|iq:prime-29|29 chỉ chia hết cho 1 và chính nó.",
  "13|Dãy 2, 5, 10, 17, 26, số tiếp theo là số nào?|37|35|36|41|iq:square-plus1|Các số bằng bình phương cộng 1: 1, 4, 9, 16, 25, 36 rồi cộng 1.",
  "13|Nếu một số chia hết cho 9 thì tổng các chữ số của nó thế nào?|Chia hết cho 9|Luôn bằng 9|Là số lẻ|Chia hết cho 5|iq:div9-rule|Dấu hiệu chia hết cho 9 là tổng các chữ số chia hết cho 9.",
  "13|Ba số tự nhiên liên tiếp có tổng 30, số ở giữa là số nào?|10|9|11|15|iq:three-consecutive|Ba số là 9, 10, 11 nên số giữa là 10.",
  "13|Một hình chữ nhật có chu vi 20 cm, chiều dài 6 cm thì chiều rộng là bao nhiêu?|4 cm|5 cm|6 cm|8 cm|iq:rect-width|Nửa chu vi là 10 cm, trừ chiều dài 6 cm còn 4 cm.",
  "14|Dãy 1, 8, 27, 64, số tiếp theo là số nào?|125|100|81|216|iq:cubes|Đó là lập phương của 1, 2, 3, 4 rồi 5.",
  "14|Nếu x + 5 = 12 và y = x + 3, y bằng bao nhiêu?|10|7|12|15|iq:algebra-xy|x bằng 7 nên y bằng 7 cộng 3 bằng 10.",
  "14|Một chiếc bánh được cắt 3 nhát thẳng qua tâm, tối đa tạo mấy phần?|6 phần|3 phần|4 phần|8 phần|iq:cake-cuts|Ba đường thẳng qua tâm chia bánh thành 6 phần.",
  "14|Số nào khi nhân với chính nó cho kết quả 144?|12|14|16|24|iq:sqrt144|12 nhân 12 bằng 144."};
 static final String[] EQ_FACTS={
  "6|Bạn bị ngã và khóc, bé nên làm gì?|Hỏi bạn có đau không và gọi người lớn|Cười bạn|Bỏ đi chơi tiếp|Giấu đồ của bạn|eq:friend-fell|Quan tâm và nhờ người lớn giúp khi bạn bị đau.",
  "6|Khi vui, khuôn mặt thường thế nào?|Mỉm cười|Nhăn mặt khóc|Quay đi giận|Nhắm mắt ngủ|eq:happy-face|Mỉm cười thường thể hiện niềm vui.",
  "6|Bé làm đổ nước của bạn, bé nên nói gì?|Xin lỗi, để mình lau giúp|Không phải lỗi của mình|Bạn tự lau đi|Không nói gì|eq:spill-sorry|Nhận lỗi và giúp sửa là cách cư xử tốt.",
  "7|Bạn mới vào lớp và ngồi một mình, bé nên làm gì?|Mời bạn chơi cùng|Trêu bạn|Giấu cặp của bạn|Không cho bạn ngồi gần|eq:new-friend|Mời bạn cùng chơi giúp bạn đỡ cô đơn.",
  "7|Khi đang rất giận, cách nào giúp bé bình tĩnh?|Hít thở chậm và đếm đến mười|La hét thật to|Ném đồ|Đánh bạn|eq:calm-angry|Hít thở chậm giúp cơ thể và đầu óc dịu lại.",
  "7|Bạn cho bé mượn bút, bé nên nói gì?|Cảm ơn bạn|Không cần nói|Bút này xấu quá|Mình giữ luôn nhé|eq:thank-pencil|Nói cảm ơn thể hiện sự trân trọng.",
  "8|Bạn thắng trò chơi, bé thua và hơi buồn. Cách cư xử đẹp là gì?|Chúc mừng bạn và chơi tiếp vui vẻ|Giận và bỏ về|Nói bạn gian lận|Giấu đồ chơi|eq:lose-game|Chúc mừng người thắng thể hiện tinh thần đẹp.",
  "8|Bé thấy bạn bị trêu chọc, bé nên làm gì?|Đứng về phía bạn và báo thầy cô|Cười theo|Quay video trêu tiếp|Bỏ đi như không thấy|eq:teased-friend|Bảo vệ bạn và nhờ người lớn giúp là việc đúng.",
  "8|Khi không hiểu bài, bé nên làm gì?|Hỏi thầy cô hoặc bạn để được giải thích|Giấu và chép bài|Bỏ bài trống|Khóc và bỏ học|eq:ask-teacher|Hỏi khi chưa hiểu giúp bé học được điều mới.",
  "8|Bé muốn chơi đồ chơi bạn đang cầm, bé nên làm gì?|Xin phép và chờ đến lượt|Giật lấy ngay|Giấu đồ chơi khác|Khóc thật to|eq:wait-turn|Xin phép và chờ lượt thể hiện sự tôn trọng bạn.",
  "9|Bạn nói điều làm bé tổn thương, cách đáp lại tốt là gì?|Nói bình tĩnh rằng mình buồn và mong bạn dừng lại|Chửi lại bạn|Đánh bạn|Nói xấu bạn với mọi người|eq:hurt-words|Nói rõ cảm xúc một cách bình tĩnh giúp bạn hiểu.",
  "9|Khi làm việc nhóm, điều quan trọng là gì?|Lắng nghe và chia việc công bằng|Chỉ làm theo ý mình|Để một bạn làm hết|Tranh giành phần dễ|eq:teamwork|Lắng nghe và chia việc giúp cả nhóm cùng tiến bộ.",
  "9|Bé hứa giúp mẹ dọn bàn nhưng muốn chơi tiếp, bé nên làm gì?|Giữ lời hứa rồi chơi sau|Giấu đi chơi|Nói dối là đã dọn|Giận mẹ|eq:keep-promise|Giữ lời hứa tạo niềm tin với mọi người.",
  "9|Bạn khóc vì nhớ nhà, bé có thể giúp thế nào?|Ngồi cạnh, lắng nghe và an ủi bạn|Bảo bạn đừng khóc nữa|Kể chuyện cười trêu bạn|Bỏ bạn một mình|eq:homesick|Lắng nghe và ở bên giúp bạn cảm thấy được quan tâm.",
  "10|Bé mắc lỗi trong bài kiểm tra, suy nghĩ nào tích cực?|Mình sẽ xem lại để lần sau làm tốt hơn|Mình thật kém cỏi|Tại đề quá khó nên không cần học|Giấu bài không cho ai biết|eq:mistake-learn|Xem lỗi là cơ hội để học và tiến bộ.",
  "10|Hai bạn cùng muốn một quả bóng, cách giải quyết công bằng là gì?|Thỏa thuận thay phiên nhau chơi|Ai mạnh hơn thì lấy|Giấu quả bóng|Không ai được chơi|eq:share-ball|Thay phiên nhau giúp cả hai đều được chơi.",
  "10|Khi bạn chia sẻ bí mật buồn và không muốn ai biết, bé nên làm gì?|Giữ kín, trừ khi bạn có thể bị nguy hiểm|Kể cho cả lớp|Đăng lên mạng|Dùng để trêu bạn|eq:keep-secret|Giữ bí mật thể hiện sự tin cậy, trừ khi cần bảo vệ bạn khỏi nguy hiểm.",
  "10|Bé cảm thấy lo lắng trước khi thuyết trình, cách nào giúp ích?|Luyện tập trước và hít thở chậm|Bỏ trốn|Không chuẩn bị gì|Thức cả đêm lo lắng|eq:presentation-nerves|Chuẩn bị kỹ và hít thở chậm giúp giảm lo lắng.",
  "11|Bạn có ý kiến khác bé trong thảo luận, bé nên làm gì?|Lắng nghe lý do của bạn rồi trình bày ý mình|Ngắt lời bạn|Nói ý bạn luôn sai|Bỏ đi không thảo luận|eq:different-opinion|Tôn trọng ý kiến khác giúp cuộc thảo luận tốt hơn.",
  "11|Khi thấy mình sắp nói điều làm bạn buồn, bé nên làm gì?|Dừng lại, nghĩ rồi nói nhẹ nhàng hơn|Nói ngay cho hả giận|Nói to hơn|Nhờ bạn khác nói hộ|eq:pause-before-speak|Dừng lại suy nghĩ giúp tránh làm tổn thương người khác.",
  "11|Một bạn ít nói trong nhóm, bé giúp bạn tham gia bằng cách nào?|Hỏi ý kiến của bạn một cách thân thiện|Bỏ qua bạn|Ép bạn nói thật nhiều|Cười khi bạn nói|eq:quiet-friend|Mời bạn chia sẻ giúp bạn cảm thấy được tôn trọng.",
  "11|Khi bị phê bình đúng, thái độ tốt là gì?|Lắng nghe và sửa điều chưa tốt|Giận người phê bình|Phủ nhận mọi thứ|Bỏ cuộc|eq:accept-feedback|Lắng nghe góp ý đúng giúp mình tiến bộ.",
  "12|Bạn thân rủ bé làm việc sai quy định, bé nên làm gì?|Từ chối và giải thích lý do|Làm theo vì sợ mất bạn|Làm rồi đổ lỗi cho bạn|Quay lại khoe mọi người|eq:peer-pressure|Từ chối việc sai là dũng cảm và đúng đắn.",
  "12|Khi tức giận với em nhỏ, cách xử lý an toàn là gì?|Đi ra chỗ khác bình tĩnh rồi nói chuyện sau|Đánh em|La mắng em thật lâu|Giấu đồ của em|eq:angry-sibling|Tạm rời đi giúp tránh làm tổn thương em khi đang giận.",
  "12|Nhận ra bạn đang buồn dù bạn nói không sao, bé nên làm gì?|Nhẹ nhàng hỏi và cho bạn thời gian chia sẻ|Ép bạn nói ngay|Kể cho mọi người|Trêu bạn là yếu đuối|eq:notice-sad|Quan tâm nhẹ nhàng giúp bạn cảm thấy an toàn.",
  "12|Khi đạt kết quả tốt, cách chia sẻ niềm vui đẹp là gì?|Vui và cảm ơn người đã giúp mình|Khoe khoang làm bạn buồn|Chê bạn kém hơn|Giấu không nói với ai|eq:share-success|Biết ơn và khiêm tốn giúp niềm vui trọn vẹn hơn.",
  "13|Bé thấy một bạn bị loại khỏi trò chơi vì khác biệt, bé nên làm gì?|Mời bạn tham gia và nhắc mọi người tôn trọng nhau|Đứng xem|Hùa theo loại bạn|Quay đi nơi khác|eq:include-others|Bao dung và mời bạn tham gia là việc tử tế.",
  "13|Khi kế hoạch thay đổi bất ngờ làm bé thất vọng, cách nghĩ nào lành mạnh?|Chấp nhận và tìm cách khác phù hợp|Giận mọi người cả ngày|Bỏ mọi việc|Đổ lỗi cho bạn|eq:plan-change|Linh hoạt thích ứng giúp vượt qua thất vọng.",
  "13|Lắng nghe chủ động nghĩa là gì?|Chú ý nghe, không ngắt lời và hiểu cảm xúc người nói|Vừa nghe vừa chơi điện thoại|Chỉ chờ để nói ý mình|Nghe một nửa rồi đoán|eq:active-listening|Lắng nghe chủ động giúp hiểu người khác thật sự.",
  "13|Khi xin lỗi, điều nào quan trọng nhất?|Chân thành nhận lỗi và sửa chữa|Nói xin lỗi thật nhanh cho xong|Đổ lỗi hoàn cảnh|Tặng quà để khỏi xin lỗi|eq:sincere-apology|Xin lỗi chân thành cần nhận lỗi và sửa chữa.",
  "14|Bạn đang gặp khó khăn nhưng từ chối giúp đỡ, bé nên làm gì?|Tôn trọng ý bạn và cho biết mình luôn sẵn sàng giúp|Ép bạn nhận giúp|Giận bạn|Kể cho mọi người bạn khó tính|eq:respect-help|Tôn trọng lựa chọn của bạn đồng thời thể hiện sự quan tâm.",
  "14|Khi tranh luận gay gắt, dấu hiệu nào cho thấy nên tạm dừng?|Cả hai đều nói to và không còn lắng nghe nhau|Một người mỉm cười|Cuộc nói chuyện yên tĩnh|Mọi người đang ghi chép|eq:pause-argument|Tạm dừng khi mất bình tĩnh giúp tránh nói điều hối tiếc.",
  "14|Đặt mình vào vị trí người khác giúp bé điều gì?|Hiểu cảm xúc và lý do của họ hơn|Luôn thắng tranh luận|Không cần xin lỗi|Đoán được mọi suy nghĩ|eq:empathy|Đồng cảm giúp cư xử tử tế và công bằng hơn.",
  "14|Khi mắc sai lầm lớn, bước đầu tiên nên làm là gì?|Thừa nhận và tìm cách khắc phục|Giấu kín|Đổ lỗi người khác|Bỏ chạy|eq:big-mistake|Thừa nhận và khắc phục là cách chịu trách nhiệm."};
 // Merged banks: built once at class load, cached in code
 // (offline, no network, no AI generation at runtime).
 static final String[][] HIST_ALL=merge(HIST,
  concat(pairQs(CAPITALS,8,5,"Thủ đô của %s là thành phố nào?","hist:capital:"),
   specQs(HIST_FACTS)));
 static final String[][] PHYS_ALL=merge(PHYS,
  concat(pairQs(UNITS,10,2,"Đơn vị đo %s là gì?","phys:unit:"),
   specQs(PHYS_FACTS)));
 static final String[][] BIO_ALL=merge(BIO,
  concat(animalQs(),specQs(BIO_FACTS)));
 static final String[][] ENG_ALL=merge(ENG,
  pairQs(VOCAB,6,8,"\\\"%s\\\" nghĩa là gì?","eng:vocab:"));
 static final String[][] VIET_ALL=merge(VIET,
  concat(pairQs(ANTONYMS,7,4,"Từ trái nghĩa với \\\"%s\\\" là từ nào?","viet:antonym:"),
   specQs(VIET_FACTS)));
 static final String[][] GEO_ALL=specQs(GEO_FACTS).toArray(new String[0][]);
 static final String[][] TECH_ALL=specQs(TECH_FACTS).toArray(new String[0][]);
 static final String[][] LIFE_ALL=specQs(LIFE_FACTS).toArray(new String[0][]);
 static final String[][] SAFETY_ALL=specQs(SAFETY_FACTS).toArray(new String[0][]);
 static final String[][] ENV_ALL=specQs(ENV_FACTS).toArray(new String[0][]);
 static final String[][] ART_ALL=specQs(ART_FACTS).toArray(new String[0][]);
 static final String[][] SPORT_ALL=specQs(SPORT_FACTS).toArray(new String[0][]);
 static final String[][] LOGIC_ALL=specQs(LOGIC_FACTS).toArray(new String[0][]);
 static final String[][] SCIENCE_ALL=specQs(SCIENCE_FACTS).toArray(new String[0][]);
 static final String[][] FOOTBALL_ALL=specQs(FOOTBALL_FACTS).toArray(new String[0][]);
 static final String[][] IQ_ALL=specQs(IQ_FACTS).toArray(new String[0][]);
 static final String[][] EQ_ALL=specQs(EQ_FACTS).toArray(new String[0][]);
 static List<String[]> concat(List<String[]> a,List<String[]> b){
  List<String[]> out=new ArrayList<>(a);out.addAll(b);return out;}
}
