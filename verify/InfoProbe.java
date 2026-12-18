import com.tyme.solar.SolarDay;
import java.time.LocalDate;

/** 常用日期信息 API 探针：确认 tyme4j 各字段的取值与空值行为。 */
public class InfoProbe {
    private static void show(int y, int m, int d) {
        SolarDay sd = SolarDay.fromYmd(y, m, d);
        System.out.println("=== " + y + "-" + m + "-" + d + " ===");
        p("星座", sd.getConstellation());
        p("公历节日", sd.getFestival());
        p("法定假日", sd.getLegalHoliday());
        p("干支日", sd.getSixtyCycleDay());
        p("物候", sd.getPhenology());
        p("数九", sd.getNineDay());
        p("三伏", sd.getDogDay());
        p("月相", sd.getPhase());
        p("年内第几天", sd.getIndexInYear());
        p("农历节日", sd.getLunarDay().getFestival());
        p("二十八宿", sd.getLunarDay().getTwentyEightStar());
        p("建除十二值", sd.getLunarDay().getDuty());
        p("农历月干支", sd.getLunarDay().getMonthSixtyCycle());
        p("农历日干支", sd.getLunarDay().getSixtyCycle());
    }

    private static void p(String label, Object o) {
        System.out.println(label + " = " + (o == null ? "null" : o.toString()));
    }

    public static void main(String[] args) {
        show(2026, 12, 18);
        show(2026, 10, 1);
        show(2026, 2, 17);
        long epoch1 = LocalDate.of(1, 1, 1).toEpochDay();
        long epoch2026 = LocalDate.of(2026, 12, 18).toEpochDay();
        System.out.println("java.time epochDay(0001-01-01) = " + epoch1);
        System.out.println("java.time gregorian days since AD1 = " + (epoch2026 - epoch1));
        System.out.println("JD gregorian epoch = " + (2440587.5 + epoch1));
    }
}
