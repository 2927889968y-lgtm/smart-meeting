import com.smartmeeting.config.AppConfig;
import com.smartmeeting.service.WhisperService;

import java.nio.file.Path;

/** BUG-003 独立复测入口：调用生产代码 WhisperService.transcribe() 验证相对模型路径修复。 */
public class Bug003Retest {
    public static void main(String[] args) {
        AppConfig.load();
        long start = System.currentTimeMillis();
        String text = new WhisperService().transcribe(Path.of(args[0]));
        long cost = System.currentTimeMillis() - start;
        String[] lines = text.split("\n");
        System.out.println("transcribe_ok=true");
        System.out.println("lines=" + lines.length + ", chars=" + text.length() + ", elapsed_ms=" + cost);
        System.out.println("first_line=" + (lines.length > 0 ? lines[0] : ""));
    }
}