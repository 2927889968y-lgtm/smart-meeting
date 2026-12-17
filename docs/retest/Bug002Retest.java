import com.smartmeeting.config.AppConfig;
import com.smartmeeting.service.WhisperService;

import java.nio.file.Path;

/** BUG-002 独立复测入口：验证过短与静音 WAV 在调用生产转写逻辑时被拒绝，不返回幻觉文本。 */
public class Bug002Retest {
    private static void check(String label, Path wav) {
        long start = System.currentTimeMillis();
        try {
            String text = new WhisperService().transcribe(wav);
            System.out.println(label + " => UNEXPECTED_OK: " + text);
        } catch (Exception e) {
            long cost = System.currentTimeMillis() - start;
            System.out.println(label + " => rejected(" + cost + "ms): " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        AppConfig.load();
        check("too_short_0.5s", Path.of(args[0]));
        check("silent_2.0s", Path.of(args[1]));
    }
}