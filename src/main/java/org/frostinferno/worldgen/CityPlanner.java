package org.frostinferno.worldgen;

import java.util.*;

/** Pure deterministic planning core. Sites and traversable routes must be measured by a terrain adapter.
 * This class does not generate chunks or place blocks. */
public final class CityPlanner {
    public enum Kind { PALACE, GATE, HALL, TOWER, RESIDENCES, CLIFF_HOMES }
    public record Site(int id, int x, int y, int z, int radius, int clearance,
                       double support, boolean cliff) {
        public Site {
            if (radius < 0 || clearance < 0 || !Double.isFinite(support)
                    || support < 0 || support > 1) throw new IllegalArgumentException("Invalid site");
        }
    }
    /** Cost supplied by terrain adapter; route must have verified clearance and foundations. */
    public record Route(int from, int to, double cost) {
        public Route {
            if (from == to || !Double.isFinite(cost) || cost <= 0)
                throw new IllegalArgumentException("Invalid route");
        }
    }
    public record District(Site site, Kind kind) {}
    public record Plan(List<District> districts, List<Route> connections) {
        public Plan {
            districts = List.copyOf(districts);
            connections = List.copyOf(connections);
        }
    }
    private static double distance(Site a, Site b) {
        return Math.hypot((double)a.x-b.x,(double)a.z-b.z);
    }
    private static boolean overlaps(Site a, Site b) {
        return distance(a,b) < (double)a.radius+b.radius+4
                && Math.abs((long)a.y-b.y) < Math.max(a.clearance,b.clearance);
    }
    private static double palaceScore(Site s, double cx, double cz) {
        return 2.0*s.radius + s.clearance + 45*s.support
                - 0.15*Math.hypot(s.x-cx,s.z-cz);
    }
    private static Kind kind(Site s, Site palace, long seed, int count) {
        if (s.cliff && s.clearance >= 12) return Kind.CLIFF_HOMES;
        if (count == 1) return Kind.GATE;
        if (s.clearance >= 34 && s.radius >= 9 && s.y > palace.y-15) return Kind.TOWER;
        if (s.radius >= 18 && s.clearance >= 22 && count % 3 == 0) return Kind.HALL;
        return new Random(seed ^ ((long)s.id*0x9E3779B97F4A7C15L)).nextInt(5)==0
                && s.clearance>=26 && s.radius>=8 ? Kind.TOWER : Kind.RESIDENCES;
    }
    public static Optional<Plan> plan(Collection<Site> measured, Collection<Route> routes,
                                      long seed, int maximumDistricts) {
        if (maximumDistricts < 2) throw new IllegalArgumentException("At least two districts");
        Map<Integer,Site> sites = new TreeMap<>();
        for (Site s: measured) {
            if (sites.putIfAbsent(s.id,s)!=null) throw new IllegalArgumentException("Duplicate site");
        }
        if (sites.isEmpty()) return Optional.empty();
        double cx=sites.values().stream().mapToInt(Site::x).average().orElse(0);
        double cz=sites.values().stream().mapToInt(Site::z).average().orElse(0);
        List<Site> palaces = sites.values().stream()
                .filter(s->s.radius>=24 && s.clearance>=42 && s.support>=0.85 && !s.cliff)
                .sorted(Comparator.<Site>comparingDouble(s->palaceScore(s,cx,cz)).reversed()
                        .thenComparingInt(Site::id)).toList();
        List<Route> edges=routes.stream().filter(r->sites.containsKey(r.from)&&sites.containsKey(r.to))
                .sorted(Comparator.comparingDouble(Route::cost).thenComparingInt(Route::from)
                        .thenComparingInt(Route::to)).toList();
        for (Site palace: palaces) {
            Map<Integer,District> selected=new LinkedHashMap<>();
            selected.put(palace.id,new District(palace,Kind.PALACE));
            List<Route> connections=new ArrayList<>();
            while(selected.size()<maximumDistricts) {
                Route best=null; Site next=null;
                for(Route r:edges) {
                    boolean from=selected.containsKey(r.from), to=selected.containsKey(r.to);
                    if(from==to) continue;
                    Site s=sites.get(from?r.to:r.from);
                    if(s.radius<7 || s.clearance<12 || s.support<0.7) continue;
                    if(selected.values().stream().anyMatch(d->overlaps(d.site,s))) continue;
                    best=r; next=s; break;
                }
                if(best==null) break;
                selected.put(next.id,new District(next,kind(next,palace,seed,selected.size())));
                connections.add(best);
            }
            if(selected.size()>=2) return Optional.of(new Plan(new ArrayList<>(selected.values()),connections));
        }
        return Optional.empty();
    }
}
