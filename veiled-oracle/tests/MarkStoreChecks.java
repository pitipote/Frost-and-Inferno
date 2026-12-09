import org.silentcrown.oracle.MarkStore;
import java.nio.file.*;
import java.util.*;
public class MarkStoreChecks{
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("wraith-mark-test"),file=dir.resolve("marks.properties");
  UUID p=UUID.randomUUID(),q=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
  Files.writeString(file,p+"="+a+",4,0\n");
  MarkStore s=new MarkStore();s.load(file);if(!s.contains(p,a))throw new AssertionError("legacy");
  if(!s.put(p,new MarkStore.Mark(b,4,0)))throw new AssertionError("second source");
  if(s.put(p,new MarkStore.Mark(b,4,0)))throw new AssertionError("duplicate");
  s.put(q,new MarkStore.Mark(b,0,1));s.save(file);
  MarkStore t=new MarkStore();t.load(file);if(!t.get(p).equals(s.get(p))||!t.contains(q)||t.get(p).size()!=2)throw new AssertionError("reload");
  if(!t.removeSource(a).equals(Set.of(p))||t.contains(p,a)||!t.contains(p,b)||!t.contains(q,b))throw new AssertionError("source specificity");
  t.remove(p);if(!t.contains(q,b))throw new AssertionError("player cure specificity");
  t.remove(q);t.save(file);s.load(file);if(s.contains(p)||s.contains(q))throw new AssertionError("cleared");
  System.out.println("Multi-source persistence, migration, duplicate prevention and cure checks passed");
 }
}