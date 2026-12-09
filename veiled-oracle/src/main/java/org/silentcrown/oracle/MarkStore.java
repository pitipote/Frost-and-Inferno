package org.silentcrown.oracle;
import java.io.*;
import java.nio.file.*;
import java.util.*;
/** One saved record per player and source. Reads the old single-source format. */
public final class MarkStore {
 public record Mark(UUID source,int apple,int enchanted){}
 private final Map<UUID,LinkedHashMap<UUID,Mark>> marks=new HashMap<>();
 public List<Mark> get(UUID player){var m=marks.get(player);return m==null?List.of():List.copyOf(m.values());}
 public boolean contains(UUID player){return marks.containsKey(player);}
 public boolean contains(UUID player,UUID source){var m=marks.get(player);return m!=null&&m.containsKey(source);}
 public boolean put(UUID player,Mark mark){return marks.computeIfAbsent(player,k->new LinkedHashMap<>()).putIfAbsent(mark.source(),mark)==null;}
 public boolean remove(UUID player){return marks.remove(player)!=null;}
 public Set<UUID> removeSource(UUID source){
  Set<UUID> changed=new HashSet<>();
  marks.entrySet().removeIf(e->{if(e.getValue().remove(source)!=null)changed.add(e.getKey());return e.getValue().isEmpty();});
  return changed;
 }
 public void load(Path path)throws IOException{
  marks.clear();if(!Files.exists(path))return;
  Properties p=new Properties();try(var in=Files.newInputStream(path)){p.load(in);}
  for(String k:p.stringPropertyNames())try{
   UUID player=UUID.fromString(k);
   for(String record:p.getProperty(k).split(";")){
    String[] a=record.split(",");if(a.length!=3)throw new IllegalArgumentException("Invalid mark");
    put(player,new Mark(UUID.fromString(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2])));
   }
  }catch(RuntimeException malformed){System.err.println("[Dream Wraith] Invalid mark record: "+k);}
 }
 public void save(Path path)throws IOException{
  Files.createDirectories(path.getParent());Properties p=new Properties();
  marks.forEach((k,v)->{StringJoiner values=new StringJoiner(";");for(Mark m:v.values())values.add(m.source()+","+m.apple()+","+m.enchanted());p.setProperty(k.toString(),values.toString());});
  Path temp=path.resolveSibling(path.getFileName()+".tmp");try(var out=Files.newOutputStream(temp)){p.store(out,"Dream Wraith source-linked marks v2");}
  try{Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}
 }
}