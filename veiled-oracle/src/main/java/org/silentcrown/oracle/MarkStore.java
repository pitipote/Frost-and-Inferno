package org.silentcrown.oracle;
import java.io.*;
import java.nio.file.*;
import java.util.*;
/** World-local persistence; no entity chunk loading and no external network. */
public final class MarkStore {
 public record Mark(UUID source,int apple,int enchanted){}
 private final Map<UUID,Mark> marks=new HashMap<>();
 public Mark get(UUID player){return marks.get(player);}
 public boolean contains(UUID player){return marks.containsKey(player);}
 public void put(UUID player,Mark mark){marks.put(player,mark);}
 public boolean remove(UUID player){return marks.remove(player)!=null;}
 public Set<UUID> removeSource(UUID source){Set<UUID> removed=new HashSet<>();marks.entrySet().removeIf(e->{if(!e.getValue().source().equals(source))return false;removed.add(e.getKey());return true;});return removed;}
 public void load(Path path)throws IOException{
  marks.clear();if(!Files.exists(path))return;
  Properties p=new Properties();try(var in=Files.newInputStream(path)){p.load(in);}
  for(String k:p.stringPropertyNames())try{String[] a=p.getProperty(k).split(",");marks.put(UUID.fromString(k),new Mark(UUID.fromString(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2])));}catch(RuntimeException malformed){System.err.println("[Dream Wraith] Invalid mark record: "+k);}
 }
 public void save(Path path)throws IOException{
  Files.createDirectories(path.getParent());Properties p=new Properties();
  marks.forEach((k,v)->p.setProperty(k.toString(),v.source()+","+v.apple()+","+v.enchanted()));
  Path temp=path.resolveSibling(path.getFileName()+".tmp");try(var out=Files.newOutputStream(temp)){p.store(out,"Dream Wraith source-linked marks");}
  try{Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}
 }
}