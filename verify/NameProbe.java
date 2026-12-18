import com.tyme.solar.SolarDay;

/** 确认各 tyme4j 对象的 getName()/toString() 取值，供 UI 文案使用。 */
public class NameProbe {
    private static void p(String label, Object o) {
        if (o == null) { System.out.println(label + " = null"); return; }
        String name = "?";
        try { name = (String) o.getClass().getMethod("getName").invoke(o); } catch (Exception ignored) {}
        System.out.println(label + " getName=" + name + " toString=" + o);
    }

    public static void main(String[] args) {
        SolarDay sd = SolarDay.fromYmd(2026, 10, 1);
        p("solarFestival", sd.getFestival());
        p("legalHoliday", sd.getLegalHoliday());
        p("phase", sd.getPhase());
        p("phenology", sd.getPhenology());
        p("constellation", sd.getConstellation());
        p("twentyEightStar", sd.getLunarDay().getTwentyEightStar());
        p("duty", sd.getLunarDay().getDuty());
        p("ganzhiDay", sd.getSixtyCycleDay().getSixtyCycle());
        p("lunarFestival", SolarDay.fromYmd(2026, 2, 17).getLunarDay().getFestival());
    }
}
