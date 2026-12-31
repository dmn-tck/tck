package org.omg.dmn.tck;

import freemarker.template.Configuration;
import org.junit.Test;

import java.io.StringWriter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class OverviewTemplateTest {

    @Test
    public void chartCountsStayAlignedWithLabelsAboveOneThousand() throws Exception {
        Configuration cfg = new Configuration(Configuration.VERSION_2_3_0);
        cfg.setClassForTemplateLoading(Reporter.class, "/");
        cfg.setLocale(Locale.US);

        Map<String, Object> counts = Map.of(
                "name", "counts", "title", "Results", "labels", List.of("A", "B"),
                "dataset", List.of(Map.of("data", List.of(1861, 1000, 1200, 1390)),
                                   Map.of("data", List.of(1, 2, 3, 4))));
        StringWriter html = new StringWriter();
        cfg.getTemplate("/templates/overview.ftl").process(Map.of(
                "vendor", Map.of("name", "Vendor", "product", "Product", "version", "1", "lastUpdate", "2026-01-01"),
                "header", new ReportHeader(5461, 2, 1),
                "tByLabels", new ReportTable(),
                "cbl", counts,
                "cblp", Map.of("name", "percent", "labels", List.of(), "dataset", List.of())), html);

        Matcher series = Pattern.compile("data:\\s*\\[([^\\]]*)\\]").matcher(html.toString());
        for (String expected : List.of("1861,1", "1000,2", "1200,3", "1390,4")) {
            assertTrue("Missing chart series for " + expected, series.find());
            assertEquals(expected, series.group(1).replaceAll("\\s+", ""));
        }
    }
}
