package io.github.terry.gframetv.m;
import android.content.*;
import java.io.*;import java.net.*;import java.security.MessageDigest;
import java.util.*;import org.json.*;
// AI-generated adaptive questions (Terry 2026-12-31): OFF by
// default, NO provider key in APK/repo. TV -> parent HTTPS
// proxy/VPS AI team -> provider; TV holds only the revocable
// device token already stored encrypted by AiEnglish. Only
// aggregate progress is sent (subject, target level, accuracy
// and streak buckets, hashes of used AI concepts): never the
// child's name, DOB, photos, album links or device IDs.
// Generated rows are strictly validated, cached on TV, and
// merged with the built-in/open packs; any failure/quota/
// timeout/cancel silently falls back to those packs.
final class AiQuiz{
 static final String[] SUBJECTS={"IQ","EQ","Khoa học tự nhiên xã hội",
  "Tư duy logic","Kỹ năng sống","An toàn","Môi trường","Lịch sử",
  "Vật lý","Sinh học","Tiếng Việt","Địa lý","Công nghệ",
  "Nghệ thuật","Thể thao","Bóng đá"};
 static volatile int generation;static volatile HttpURLConnection active;
 static volatile boolean busy;
 static volatile Map<String,List<String[]>> cache=new HashMap<>();
 static SharedPreferences p(Context c){return c.getSharedPreferences("Main",0);}
 static boolean enabled(Context c){
  return p(c).getBoolean("ai_quiz_enabled",false)&&AiEnglish.enabled(c);}
 // Parent pairing (QR/phone handoff later): endpoint+device
 // token only; provider keys stay as proxy/VPS secrets.
 static boolean configure(Context c,String endpoint,String deviceToken){
  if(!AiEnglish.configure(c,endpoint,deviceToken))return false;
  // Clear the 6h fetch throttle so a fresh pairing fetches
  // its first AI batch immediately instead of waiting.
  p(c).edit().putBoolean("ai_quiz_enabled",true)
   .remove("ai_quiz_checked").putString("ai_quiz_status","paired")
   .remove("ai_quiz_error").commit();return true;}
 static void disable(Context c){cancel();
  p(c).edit().putBoolean("ai_quiz_enabled",false)
   .putString("ai_quiz_status","off").commit();}
 // Parent-visible diagnostics (no token/endpoint shown):
 // last fetch outcome, cached/unused counts, last AI use.
 static void noteStatus(Context c,String status,String error){
  SharedPreferences.Editor e=p(c).edit()
   .putString("ai_quiz_status",status);
  if(error==null)e.remove("ai_quiz_error");
  else e.putString("ai_quiz_error",error);
  e.commit();}
 static void noteServed(Context c,String subj){
  p(c).edit().putLong("ai_quiz_last_used",System.currentTimeMillis())
   .putString("ai_quiz_last_used_subject",subj)
   .putInt("ai_quiz_used_count",
    p(c).getInt("ai_quiz_used_count",0)+1).commit();}
 static String fmtTime(long t){
  if(t<=0)return "-";
  return new java.text.SimpleDateFormat("dd/MM HH:mm",Locale.US)
   .format(new Date(t));}
 static String diagnosticText(Context c,boolean vi){
  loadCached(c);SharedPreferences q=p(c);
  int cached=rows("IQ").size()+rows("EQ").size();
  int unused=unused(c,"IQ")+unused(c,"EQ");
  String st=q.getString("ai_quiz_status",
   enabled(c)?"paired":"off");
  String err=q.getString("ai_quiz_error","");
  String status;
  if(!enabled(c))status=vi?"chưa ghép nối / đang tắt":"not paired / off";
  else if("ok".equals(st))status=vi?"tải thành công":"fetch OK";
  else if("fetching".equals(st))status=vi?"đang tải câu AI":"fetching AI questions";
  else if("paired".equals(st))status=vi?"đã ghép nối, chờ tải câu đầu tiên":"paired, waiting for first fetch";
  else if("waiting".equals(st))status=vi?"đã có đủ câu trong bộ nhớ, chờ lượt tải sau":"cache sufficient, waiting for next fetch";
  else if("quota".equals(st))status=vi?"hết hạn mức hôm nay / bị giới hạn (429)":"daily quota / rate limit (429)";
  else if("auth".equals(st))status=vi?"Worker từ chối mã ghép nối (401/403) - kiểm tra DEVICE_TOKEN":"Worker rejected pairing code (401/403) - check DEVICE_TOKEN";
  else if("error".equals(st))status=(vi?"lỗi tải: ":"fetch error: ")+err;
  else status=st;
  long fetch=q.getLong("ai_quiz_last_fetch",0);
  long used=q.getLong("ai_quiz_last_used",0);
  String usedSubj=q.getString("ai_quiz_last_used_subject","");
  return (vi?"Trạng thái AI: ":"AI status: ")+status
   +(vi?" · câu AI trong máy: ":" · AI questions on TV: ")
   +cached+(vi?" (chưa dùng ":" (unused ")+unused+")"
   +(vi?" · tải gần nhất: ":" · last fetch: ")+fmtTime(fetch)
   +(vi?" · câu AI gần nhất: ":" · last AI question: ")
   +(used>0?fmtTime(used)+(usedSubj.isEmpty()?"":" ("+usedSubj+")")
     :(vi?"chưa xuất hiện":"none yet"));}
 static void cancel(){generation++;HttpURLConnection c=active;active=null;
  if(c!=null)c.disconnect();}
 static boolean subjectOk(String s){
  for(String x:SUBJECTS)if(x.equals(s))return true;return false;}
 static String key(String subj,String field){
  return "ai_quiz_"+field+"_"+subj.hashCode();}
 static double level(Context c,String subj){
  float d=p(c).getFloat(key(subj,"level"),-1);
  if(d<0){int age=Kids.childAge(c);d=age>0?age+1:8;}
  return Math.max(4,Math.min(18,d));}
 // Pure adaptive step: correct answers raise the target,
 // longer streaks raise it faster; a wrong answer eases it.
 static double adapt(double level,boolean correct,int streak){
  double d=correct?0.12+0.04*Math.min(4,Math.max(0,streak)):-0.18;
  return Math.max(4,Math.min(18,level+d));}
 static void record(Context c,String subj,boolean correct){
  if(!subjectOk(subj))return;
  SharedPreferences q=p(c);
  int att=q.getInt(key(subj,"att"),0)+1;
  int ok=q.getInt(key(subj,"ok"),0)+(correct?1:0);
  int streak=correct?q.getInt(key(subj,"streak"),0)+1:0;
  float ema=q.getFloat(key(subj,"ema"),0.5f);
  ema=(float)(ema*0.85+(correct?0.15:0));
  double lv=adapt(level(c,subj),correct,streak);
  q.edit().putInt(key(subj,"att"),att).putInt(key(subj,"ok"),ok)
   .putInt(key(subj,"streak"),streak).putFloat(key(subj,"ema"),ema)
   .putFloat(key(subj,"level"),(float)lv).commit();}
 static List<String[]> rows(String subj){
  List<String[]> r=cache.get(subj);
  return r==null?new ArrayList<String[]>():r;}
 static File cacheFile(Context c){
  return new File(c.getFilesDir(),"ai-quiz-cache.json");}
 static void loadCached(Context c){
  if(!cache.isEmpty())return;
  try{File f=cacheFile(c);if(!f.exists()||f.length()>2*1024*1024)return;
   cache=parse(new String(readAll(f),"UTF-8"),null);
  }catch(Exception e){noteStatus(c,"error","cache");}}
 static byte[] readAll(File f)throws Exception{
  ByteArrayOutputStream o=new ByteArrayOutputStream();
  InputStream in=new FileInputStream(f);byte[] b=new byte[8192];int n;
  while((n=in.read(b))>0)o.write(b,0,n);in.close();return o.toByteArray();}
 static String hash(String s){
  try{byte[] d=MessageDigest.getInstance("SHA-256")
    .digest(s.getBytes("UTF-8"));StringBuilder o=new StringBuilder();
   for(int i=0;i<8;i++)o.append(String.format("%02x",d[i]));return o.toString();
  }catch(Exception e){return "";}}
 // Foreground-only prefetch: at most one batch / 6h and
 // 4 batches/day locally (proxy also rate-limits), only
 // when IQ/EQ cache is running low or stale.
 static void checkAsync(final Context ctx){
  final Context c=ctx.getApplicationContext();loadCached(c);
  if(!enabled(c)||busy)return;
  // Record the attempt time up front so the parent status
  // line shows a fetch was tried even when it fails.
  p(c).edit().putLong("ai_quiz_last_fetch",
   System.currentTimeMillis()).commit();
  SharedPreferences q=p(c);long now=System.currentTimeMillis();
  if(now-q.getLong("ai_quiz_checked",0)<6*3600*1000L)return;
  String day=new java.text.SimpleDateFormat("yyyyMMdd",Locale.US)
   .format(new Date(now));
  int today=day.equals(q.getString("ai_quiz_day",""))
   ?q.getInt("ai_quiz_today",0):0;
  if(today>=4){noteStatus(c,"quota",null);return;}
  if(unused(c,"IQ")>=8&&unused(c,"EQ")>=8
     &&now-q.getLong("ai_quiz_checked",0)<7*24*3600*1000L){
   noteStatus(c,"waiting",null);return;}
  noteStatus(c,"fetching",null);
  busy=true;final int gen=generation;final int todayF=today;
  final String dayF=day;
  new Thread(()->{
   try{
    JSONObject req=new JSONObject();
    req.put("task","generate_adaptive_questions");
    req.put("locale","vi");req.put("count_per_subject",4);
    JSONArray subs=new JSONArray();
    Map<String,Double> want=new HashMap<>();
    for(String s:new String[]{"IQ","EQ"}){
     double lv=level(c,s);want.put(s,lv);
     JSONObject o=new JSONObject();o.put("subject",s);
     o.put("target_level",Math.round(lv*2)/2.0);
     float ema=q.getFloat(key(s,"ema"),0.5f);
     o.put("recent_accuracy_bucket",ema<0.45?"low":ema<0.7?"mid":"high");
     int st=q.getInt(key(s,"streak"),0);
     o.put("streak_bucket",st==0?"0":st<3?"1-2":"3+");
     JSONArray avoid=new JSONArray();
     for(String id:KidsQuiz.blockedIds(c,s))
      if(id.startsWith("ai-"))avoid.put(hash(id));
     o.put("avoid_concept_hashes",avoid);subs.put(o);}
    req.put("subjects",subs);
    req.put("rules","Original Vietnamese questions only; no copied tests, no personal data, no medical/psychological diagnosis or IQ/EQ score claims. Each question: exactly 5 distinct plausible wrong options (for harder 5/6-answer variants). JSON only.");
    JSONObject r=post(c,req,gen);
    Map<String,List<String[]>> got=parse(r.toString(),want);
    if(got.isEmpty()||gen!=generation)throw new IOException("empty");
    // Merge with previous cache, dedupe by concept, cap 400.
    Map<String,List<String[]>> merged=new HashMap<>(cache);
    for(Map.Entry<String,List<String[]>> e:got.entrySet()){
     List<String[]> all=new ArrayList<>(
      merged.containsKey(e.getKey())?merged.get(e.getKey())
       :new ArrayList<String[]>());
     Set<String> seen=new HashSet<>();
     for(String[] row:all)seen.add(row[6]);
     for(String[] row:e.getValue())if(seen.add(row[6]))all.add(row);
     while(all.size()>200)all.remove(0);
     merged.put(e.getKey(),all);}
    JSONObject root=new JSONObject();root.put("version",1);
    JSONArray qs=new JSONArray();
    for(Map.Entry<String,List<String[]>> e:merged.entrySet())
     for(String[] row:e.getValue()){
      JSONObject o=new JSONObject();o.put("subject",e.getKey());
      o.put("age",Integer.parseInt(row[0]));o.put("question",row[1]);
      o.put("correct",row[2]);JSONArray w=new JSONArray();
      w.put(row[3]);w.put(row[4]);w.put(row[5]);
      if(row.length>8&&!row[8].isEmpty())w.put(row[8]);
      if(row.length>9&&!row[9].isEmpty())w.put(row[9]);
      o.put("wrong",w);
      o.put("concept",row[6]);o.put("why",row.length>7?row[7]:"");
      o.put("source","AI-generated original");
      o.put("license","original-generated");qs.put(o);}
    root.put("questions",qs);
    File tmp=new File(c.getCacheDir(),"ai-quiz-cache.tmp");
    FileOutputStream o=new FileOutputStream(tmp);
    o.write(root.toString().getBytes("UTF-8"));o.close();
    if(!tmp.renameTo(cacheFile(c))){tmp.delete();
     throw new IOException("cache");}
    cache=merged;
    q.edit().putLong("ai_quiz_checked",System.currentTimeMillis())
     .putString("ai_quiz_day",dayF).putInt("ai_quiz_today",todayF+1)
     .putString("ai_quiz_status","ok").remove("ai_quiz_error")
     .commit();
   }catch(Exception e){
    // Offline/open pack fallback; retry next foreground
    // window. Record why, for the parent status line.
    if(gen==generation){
     String m=String.valueOf(e.getMessage());
     if(m.contains("HTTP 401")||m.contains("HTTP 403"))
      noteStatus(c,"auth",m);
     else if(m.contains("HTTP 429"))noteStatus(c,"quota",m);
     else noteStatus(c,"error",m.length()>60?m.substring(0,60):m);}
   }finally{busy=false;}
  },"ai-quiz").start();}
 static int unused(Context c,String subj){
  Set<String> u=KidsQuiz.blockedIds(c,subj);int n=0;
  for(String[] r:rows(subj))if(!u.contains(r[6]))n++;return n;}
 static String questionsUrl(String endpoint){
  if(endpoint==null)return "";
  String e=endpoint.trim();
  while(e.endsWith("/"))e=e.substring(0,e.length()-1);
  return e.endsWith("/questions")?e:e+"/questions";}
 static boolean pairValueOk(String value){
  if(value==null)return false;String[] f=value.split("\t",2);
  return f.length==2&&f[0].trim().startsWith("https://")
   &&f[0].trim().length()<=300&&!f[0].contains(" ")
   &&f[1].trim().length()>=16&&f[1].trim().length()<=200;}
 // Health check only (no AI call / no quota): proves the
 // Worker URL + device token before saving the pairing.
 static boolean testPair(String endpoint,String token){
  HttpURLConnection h=null;
  try{String e=endpoint.trim();
   while(e.endsWith("/"))e=e.substring(0,e.length()-1);
   if(e.endsWith("/questions"))e=e.substring(0,e.length()-10);
   h=(HttpURLConnection)new URL(e+"/health").openConnection();
   h.setConnectTimeout(8000);h.setReadTimeout(10000);
   h.setRequestProperty("X-Device-Token",token.trim());
   return h.getResponseCode()==200;
  }catch(Exception ex){return false;}
  finally{if(h!=null)h.disconnect();}}
 static JSONObject post(Context c,JSONObject req,int gen)throws Exception{
  HttpURLConnection h=(HttpURLConnection)
   new URL(questionsUrl(AiEnglish.endpoint(c))).openConnection();
  active=h;h.setConnectTimeout(8000);h.setReadTimeout(30000);
  h.setRequestMethod("POST");h.setDoOutput(true);
  h.setRequestProperty("Content-Type","application/json");
  h.setRequestProperty("X-Device-Token",AiEnglish.key(c));
  try{
   OutputStream o=h.getOutputStream();
   o.write(req.toString().getBytes("UTF-8"));o.close();
   if(h.getResponseCode()!=200)
    throw new IOException("HTTP "+h.getResponseCode());
   ByteArrayOutputStream b=new ByteArrayOutputStream();
   InputStream in=h.getInputStream();byte[] buf=new byte[8192];int n;
   while((n=in.read(buf))>0){
    if(gen!=generation)throw new IOException("cancelled");
    b.write(buf,0,n);if(b.size()>262144)throw new IOException("large");}
   return new JSONObject(new String(b.toByteArray(),"UTF-8"));
  }finally{if(active==h)active=null;h.disconnect();}}
 static boolean banned(String s){
  String a=s.toLowerCase(Locale.ROOT);
  String[] bad={"official test","đề thi chính thức","chẩn đoán",
   "diagnosis","chỉ số iq của bé","điểm iq","điểm eq",
   "số điện thoại","địa chỉ nhà","ngày sinh của"};
  for(String x:bad)if(a.contains(x))return true;return false;}
 // Strict validation, same row shape as IqEqData. When want
 // is non-null (fresh AI batch) level must track the child's
 // adaptive target within 1.5 years and concept must be ai-*.
 static Map<String,List<String[]>> parse(String body,
   Map<String,Double> want)throws Exception{
  JSONObject root=new JSONObject(body);
  if(root.optInt("version",0)!=1)throw new IOException("version");
  JSONArray qs=root.getJSONArray("questions");
  if(qs.length()>400)throw new IOException("many");
  Map<String,List<String[]>> out=new HashMap<>();
  Set<String> seen=new HashSet<>();
  for(int i=0;i<qs.length();i++){
   JSONObject q=qs.getJSONObject(i);
   String subj=q.getString("subject");
   if(!subjectOk(subj))throw new IOException("subject");
   int age=q.getInt("age");
   String text=q.getString("question").trim();
   String ok=q.getString("correct").trim();
   String concept=q.getString("concept").trim();
   String why=q.optString("why","").trim();
   if(age<4||age>18||text.length()<8||text.length()>300
      ||ok.isEmpty()||ok.length()>160||why.length()>600
      ||!concept.startsWith("ai-")||concept.length()>80
      ||!"AI-generated original".equals(q.getString("source").trim())
      ||!"original-generated".equals(q.getString("license").trim())
      ||banned(text+" "+ok+" "+why)||!seen.add(concept))
    throw new IOException("row");
   if(want!=null&&want.containsKey(subj)
      &&Math.abs(age-want.get(subj))>1.5)
    throw new IOException("level");
   JSONArray w=q.getJSONArray("wrong");
   // 3 wrong = white; 4-5 wrong feed yellow/red variants.
   if(w.length()<3||w.length()>5)throw new IOException("wrong");
   String[] row=new String[10];
   java.util.Arrays.fill(row,"");
   row[0]=String.valueOf(age);row[1]=text;row[2]=ok;
   Set<String> opts=new HashSet<>();opts.add(ok.toLowerCase());
   for(int j=0;j<w.length();j++){
    row[j<3?3+j:8+(j-3)]=w.getString(j).trim();
    String opt=row[j<3?3+j:8+(j-3)];
    if(opt.isEmpty()||opt.length()>160
       ||!opts.add(opt.toLowerCase()))
     throw new IOException("option");}
   row[6]=concept;row[7]=why;
   if(!out.containsKey(subj))out.put(subj,new ArrayList<String[]>());
   out.get(subj).add(row);}
  return out;}
}
