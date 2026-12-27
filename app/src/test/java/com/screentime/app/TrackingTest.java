package com.screentime.app;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

public class TrackingTest {
    @Test public void chromeCoverageIsNotAddedToAppTime() {
        ChromeCoverage normal = new ChromeCoverage(10000L, 4000L);
        assertEquals(Long.valueOf(6000), normal.unattributedMs);
        assertFalse(normal.inconsistent);
        ChromeCoverage missing = new ChromeCoverage(null, 4000L);
        assertNull(missing.unattributedMs);
        ChromeCoverage inconsistent = new ChromeCoverage(2000L, 3000L);
        assertTrue(inconsistent.inconsistent);
        assertNull(inconsistent.unattributedMs);
    }
    @Test public void domainOnly() {
        assertEquals("www.example.com", DomainParser.fromAddress("https://www.Example.com/private?token=secret"));
        assertEquals("example.com", DomainParser.fromAddress("example.com/news"));
        assertNull(DomainParser.fromAddress("search words"));
        assertNull(DomainParser.fromAddress("chrome://settings"));
        assertNull(DomainParser.fromAddress("https://user:password@example.com"));
        assertNull(DomainParser.fromAddress("http://127.0.0.1/path"));
    }
    @Test public void samplingDoesNotInventSwitchesOrGaps() {
        List<Long> durations = new ArrayList<>();
        WebsiteSampler sampler = new WebsiteSampler((domain, from, to) -> durations.add(to - from));
        sampler.observe("example.com", 1000, 1000);
        sampler.observe("example.com", 3000, 3000);
        sampler.observe("example.org", 5000, 5000);
        sampler.observe("example.org", 15000, 15000);
        sampler.observe("example.org", 17000, 17000);
        sampler.observe(null, 18000, 18000);
        sampler.observe("example.org", 19000, 19000);
        assertEquals(List.of(2000L, 2000L), durations);
    }
    @Test public void clippedSessionsAndNoDoubleCounting() {
        ActivityTotals t = new ActivityTotals(100, 1000);
        t.event(ActivityTotals.Kind.RESUME,"first","a",0);
        t.event(ActivityTotals.Kind.RESUME,"second","b",300);
        t.event(ActivityTotals.Kind.PAUSE,"first","a",400);
        t.keyguard(true,500);
        t.event(ActivityTotals.Kind.RESUME,"third","c",600);
        t.keyguard(false,700);
        t.event(ActivityTotals.Kind.RESUME,"third","c",800);
        t.screen(false,900);
        Map<String,Long> totals=t.finish();
        assertEquals(Long.valueOf(200),totals.get("first"));
        assertEquals(Long.valueOf(200),totals.get("second"));
        assertEquals(Long.valueOf(100),totals.get("third"));
    }
    @Test public void noActiveTimeAfterScreenOffAndUnlockWhileScreenOff() {
        ActivityTotals t = new ActivityTotals(0,1000);
        t.event(ActivityTotals.Kind.RESUME,"p","c",100);
        t.screen(false,200);
        t.keyguard(true,250);
        t.keyguard(false,300);
        t.event(ActivityTotals.Kind.RESUME,"p","c",400);
        t.screen(true,500);
        t.event(ActivityTotals.Kind.RESUME,"p","c",600);
        assertEquals(Long.valueOf(500),t.finish().get("p"));
    }
}
