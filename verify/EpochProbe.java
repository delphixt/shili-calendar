import com.tyme.jd.JulianDay;
import com.tyme.solar.SolarDay;

/**
 * 历元验证探针：验证 tyme4j 1.5.5 的儒略日与公历日数口径。
 * 运行：javac -cp tyme4j.jar EpochProbe.java && java -cp .;tyme4j.jar EpochProbe
 */
public class EpochProbe {
    public static void main(String[] args) {
        double jd2026 = SolarDay.fromYmd(2026, 12, 18).getJulianDay().getDay();
        double jd0001 = SolarDay.fromYmd(1, 1, 1).getJulianDay().getDay();
        double jd4713bc = JulianDay.fromYmdHms(-4712, 1, 1, 12, 0, 0).getDay();
        double jd0 = JulianDay.fromJulianDay(0).getSolarTime().getYear();
        System.out.println("JD(2026-12-18 00:00) = " + jd2026);
        System.out.println("JD(0001-01-01 00:00) = " + jd0001);
        System.out.println("JD(4713BC-01-01 12:00) = " + jd4713bc);
        System.out.println("JD(0) solar year = " + jd0);
        System.out.println("days since AD1-1-1 = " + (jd2026 - jd0001));
        System.out.println("subtract(AD1) = " + SolarDay.fromYmd(2026,12,18).getJulianDay().subtract(SolarDay.fromYmd(1,1,1).getJulianDay()));
        System.out.println("J2000 = " + JulianDay.J2000);
    }
}
