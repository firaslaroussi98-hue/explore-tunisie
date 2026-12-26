package tn.exploretunisia.catalog.activity.adapter.out.images;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/**
 * @param publicPath  where browsers find imgproxy, on our own site
 * @param internalUrl where this service finds it
 * @param key         hexadecimal, the same as in imgproxy
 * @param salt        hexadecimal, the same as in imgproxy
 */
@ConfigurationProperties("etx.images")
public record ImageProperties(String publicPath, URI internalUrl, String key, String salt) {

    @Override
    public String toString() {
        return "ImageProperties[publicPath=" + publicPath + ", internalUrl=" + internalUrl + "]";
    }
}
