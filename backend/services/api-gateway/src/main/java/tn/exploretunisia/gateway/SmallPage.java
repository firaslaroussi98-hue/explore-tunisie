package tn.exploretunisia.gateway;

import org.springframework.http.MediaType;

import java.nio.charset.StandardCharsets;

/** For the few moments when the site itself cannot answer. */
final class SmallPage {

    static final MediaType TYPE = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

    private SmallPage() {
    }

    static byte[] of(String french, String arabic, String english) {
        return """
                <!doctype html>
                <html lang="fr">
                <head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
                <title>Explore Tunisia</title></head>
                <body>
                <p>%s</p>
                <p lang="ar" dir="rtl">%s</p>
                <p lang="en">%s</p>
                <p><a href="/">Explore Tunisia</a></p>
                </body>
                </html>
                """.formatted(french, arabic, english).getBytes(StandardCharsets.UTF_8);
    }
}
