package app.nevidimka.policy;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SavePolicyTest {

    private static final int VIEW_ONCE = Integer.MAX_VALUE;

    @Test
    public void ordinaryMessageIsSaved() {
        assertTrue(SavePolicy.maySave(new SavePolicy.Facts()));
    }

    @Test
    public void unknownMessageIsNotSaved() {
        assertFalse(SavePolicy.maySave(null));
    }

    @Test
    public void secretChatIsNeverSaved() {
        SavePolicy.Facts facts = new SavePolicy.Facts();
        facts.secretChat = true;
        assertFalse(SavePolicy.maySave(facts));
        assertFalse(SavePolicy.maySaveFromChat(true, false));
    }

    @Test
    public void protectedContentIsNeverSaved() {
        SavePolicy.Facts facts = new SavePolicy.Facts();
        facts.contentProtected = true;
        assertFalse(SavePolicy.maySave(facts));
        assertFalse(SavePolicy.maySaveFromChat(false, true));
        assertTrue(SavePolicy.maySaveFromChat(false, false));
    }

    @Test
    public void viewOnceMediaIsNeverSaved() {
        SavePolicy.Facts facts = new SavePolicy.Facts();
        facts.mediaTtl = VIEW_ONCE;
        assertFalse(SavePolicy.maySave(facts));
    }

    @Test
    public void disappearingMessagesAreNeverSaved() {
        SavePolicy.Facts byMessage = new SavePolicy.Facts();
        byMessage.ttl = 10;
        assertFalse(SavePolicy.maySave(byMessage));

        SavePolicy.Facts byMedia = new SavePolicy.Facts();
        byMedia.mediaTtl = 30;
        assertFalse(SavePolicy.maySave(byMedia));

        SavePolicy.Facts byChatTimer = new SavePolicy.Facts();
        byChatTimer.ttlPeriod = 86400;
        assertFalse(SavePolicy.maySave(byChatTimer));
    }

    @Test
    public void paidAndEphemeralAreNeverSaved() {
        SavePolicy.Facts paid = new SavePolicy.Facts();
        paid.paidMedia = true;
        assertFalse(SavePolicy.maySave(paid));

        SavePolicy.Facts ephemeral = new SavePolicy.Facts();
        ephemeral.ephemeral = true;
        assertFalse(SavePolicy.maySave(ephemeral));
    }

    @Test
    public void editIsSavedOnlyWhenBothVersionsMayBeSaved() {
        SavePolicy.Facts ordinary = new SavePolicy.Facts();
        SavePolicy.Facts closed = new SavePolicy.Facts();
        closed.contentProtected = true;
        assertTrue(SavePolicy.maySaveEdit(ordinary, new SavePolicy.Facts()));
        assertFalse(SavePolicy.maySaveEdit(ordinary, closed));
        assertFalse(SavePolicy.maySaveEdit(closed, ordinary));
    }
}
