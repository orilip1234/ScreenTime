import com.screentime.app.*;
import java.util.*;
public final class Smoke {
  static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
  public static void main(String[] args){
    check("example.com".equals(DomainParser.fromAddress("https://example.com/private?x=y")),"host only");
    check(DomainParser.fromAddress("chrome://settings")==null,"internal page");
    check(DomainParser.fromAddress("a search query")==null,"search text");
    check(DomainParser.fromAddress("https://user:pass@example.com")==null,"credentials");
    List<Long> times=new ArrayList<>();
    WebsiteSampler sampler=new WebsiteSampler((d,s,e)->times.add(e-s));
    sampler.observe("example.com",1000,1000);
    sampler.observe("example.com",3000,3000);
    sampler.observe("example.org",5000,5000);
    sampler.observe("example.org",15000,15000);
    sampler.observe("example.org",17000,17000);
    sampler.observe(null,19000,19000);
    check(times.equals(List.of(2000L,2000L)),"sample duration and gap");
    ActivityTotals a=new ActivityTotals(100,1000);
    a.event(ActivityTotals.Kind.RESUME,"a","x",0);
    a.event(ActivityTotals.Kind.RESUME,"b","y",300);
    a.event(ActivityTotals.Kind.PAUSE,"a","x",400);
    a.keyguard(true,500);
    a.event(ActivityTotals.Kind.RESUME,"c","z",600);
    a.keyguard(false,700);
    a.event(ActivityTotals.Kind.RESUME,"c","z",800);
    a.screen(false,900);
    check(a.finish().equals(Map.of("a",200L,"b",200L,"c",100L)),"non-overlap and lock");
    check(new ChromeCoverage(10000L,4000L).unattributedMs.equals(6000L),"Chrome remainder");
    check(new ChromeCoverage(1000L,2000L).inconsistent,"coverage mismatch");
    check(new ChromeCoverage(null,2000L).unattributedMs==null,"missing app total");
    System.out.println("Tracking engine smoke tests passed");
  }
}
