package io.github.terry.gframe;
class WakeTest{
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
 WakeGate gate=new WakeGate();long t=10000;
 check(!gate.wake(t,true));
 for(int i=0;i<100;i++){gate.off(t);t+=59999;check(!gate.wake(t,true));check(!gate.take(true));t+=3000;}
 gate.off(t);t+=60000;check(gate.wake(t,true));check(gate.take(true));gate.off(t);t+=60001;check(gate.wake(t,true));check(!gate.wake(t+1,true));check(gate.take(true));check(!gate.take(true));
 gate.off(t);t+=61000;check(gate.wake(t,true));gate.off(t+1000);check(!gate.take(true));check(!gate.wake(t+3200,true));
 gate.off(t+4000);check(!gate.wake(t+80000,false));check(!gate.take(true));
 gate.off(t+81000);check(gate.wake(t+150000,true));check(!gate.take(false));
 System.out.println("PASS: 100 rapid checks at 59999ms, 60s, 61s, cancel, duplicate, empty, sleeping");
 }}
