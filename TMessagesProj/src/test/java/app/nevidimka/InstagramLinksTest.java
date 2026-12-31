package app.nevidimka;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class InstagramLinksTest {

    @Test
    public void pagesOfInstagram() {
        assertEquals("https://www.instagram.com/reel/Abc_1/?igsh=x%3D%3D", InstagramLinks.instagramUrl("https://www.instagram.com/reel/Abc_1/?igsh=x%3D%3D"));
        assertEquals("https://instagram.com/p/Abc", InstagramLinks.instagramUrl("https://instagram.com/p/Abc"));
        assertEquals("https://WWW.Instagram.com/p/Abc", InstagramLinks.instagramUrl("HTTPS://WWW.Instagram.com/p/Abc"));
        assertEquals("https://instagram.com/name", InstagramLinks.instagramUrl("http://instagram.com/name"));
    }

    @Test
    public void everythingElseIsOpenedAsUsual() {
        for (String url : new String[]{null, "", "instagram.com", "https://instagram.com.example.org/p/1",
                "https://example.org/instagram.com", "https://notinstagram.com/", "https://help.instagram.com/",
                "https://instagram.com@example.org/", "https://user@instagram.com/", "https://instagram.com:8443/",
                "ftp://instagram.com/", "instagram://user?username=a", "tg://resolve?domain=instagram.com",
                "https://t.me/instagram", "https://instagram.com/a b"}) {
            assertNull(url, InstagramLinks.instagramUrl(url));
        }
    }
}
