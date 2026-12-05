package org.frostinferno.worldgen;

import static org.frostinferno.worldgen.CaveSurvey.Material.*;

/** Dependency-free regression executable, invoked by Gradle check. */
public final class SurveyChecks {
    private static void require(boolean ok,String message) {
        if(!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        var b=new CaveSurvey.Bounds(0,0,0,176,112,176);
        CaveSurvey.Terrain open=(x,y,z)->y<12||y>=85?ROCK:AIR;
        var survey=CaveSurvey.scan(open,b);
        var plan=survey.plan(19L,8).orElseThrow();
        require(plan.districts().size()>=2,"Flat cavern must permit connected districts");
        require(plan.districts().getFirst().kind()==CityPlanner.Kind.PALACE,"Palace first");
        require(plan.connections().size()==plan.districts().size()-1,"Connected tree");
        require(plan.equals(CaveSurvey.scan(open,b).plan(19L,8).orElseThrow()),"Deterministic");
        require(CaveSurvey.scan((x,y,z)->ROCK,b).plan(19L,8).isEmpty(),"Solid rock is not a city");
        require(CaveSurvey.scan((x,y,z)->y<12||y>=30?ROCK:AIR,b).plan(19L,8).isEmpty(),"Low ceiling rejects palace");
        var divided=CaveSurvey.scan((x,y,z)->x>=85&&x<=91?BLOCKED:open.at(x,y,z),b);
        var sites=divided.sites().stream().collect(java.util.stream.Collectors.toMap(CityPlanner.Site::id,s->s));
        require(divided.routes().stream().noneMatch(r->(sites.get(r.from()).x()<85&&sites.get(r.to()).x()>91)
                ||(sites.get(r.to()).x()<85&&sites.get(r.from()).x()>91)),"Blocked wall cannot be bridged through");
        System.out.println("Survey checks passed");
    }
}
