import org.silentcrown.oracle.MarkStore;
import java.nio.file.*;
import java.util.*;
public class MarkStoreChecks{
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("wraith-mark-test"),file=dir.resolve("marks.properties");
  UUID p=UUID.randomUUID(),q=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
  MarkStore s=new MarkStore();s.put(p,new MarkStore.Mark(a,4,0));s.put(q,new MarkStore.Mark(b,0,1));s.save(file);
  MarkStore t=new MarkStore();t.load(file);if(!t.get(p).equals(s.get(p))||!t.contains(q))throw new AssertionError("reload");
  if(!t.removeSource(a).equals(Set.of(p))||t.contains(p)||!t.contains(q))throw new AssertionError("source specificity");
  t.remove(q);t.save(file);s.load(file);if(s.contains(p)||s.contains(q))throw new AssertionError("cleared");
  System.out.println("Persistent mark checks passed");
 }
}