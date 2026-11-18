public class Uploader {
    public static void post(String url, byte[] data) {
        System.out.println("POST " + url + " (" + data.length + " bytes)");
    }
}
