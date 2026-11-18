import java.nio.charset.StandardCharsets;

public class Main {
    public static void main(String[] args) throws Exception {
        String message = "hello";

        byte[] payload = message.getBytes(StandardCharsets.UTF_8);

        Uploader.post("https://example.org/api/upload", payload);
    }
}
