package br.com.nymora.events;
public final class AtmosphereStateTest {
 public static void main(String[] args){
  AtmosphereState.reset();
  if(AtmosphereState.ready()!=0)throw new AssertionError();
  AtmosphereState.tick(1,1,true);
  AtmosphereState.tick(0,1,false);
  if(AtmosphereState.forest()<.95 || AtmosphereState.forest()>=1)throw new AssertionError();
  for(int i=0;i<200;i++)AtmosphereState.tick(0,5,false);
  if(AtmosphereState.forest()>.01 || AtmosphereState.mistScale()>1.4)throw new AssertionError();
  AtmosphereState.reset();
  if(AtmosphereState.ready()!=0 || AtmosphereState.mistScale()!=1)throw new AssertionError();
  System.out.println("AtmosphereStateTest OK");
 }
}
