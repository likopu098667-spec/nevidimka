/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;

/**
 * The buttons in the header of the main screen, where other versions have a title, with a small line
 * for the state of the connection below them.
 */
@SuppressLint("ViewConstructor")
public final class HomeButtons extends ViewGroup {

    private static final int MAX_BUTTON_WIDTH = 56;
    private static final int LEFT_MARGIN = 4;
    private static final int MENU_MARGIN = 5;
    private static final int STATUS_HEIGHT = 15;

    private final ActionBar actionBar;
    private final ArrayList<ImageButton> buttons = new ArrayList<>();
    private final TextView status;

    public HomeButtons(Context context, ActionBar actionBar) {
        super(context);
        this.actionBar = actionBar;
        status = new TextView(context);
        status.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        status.setIncludeFontPadding(false);
        status.setGravity(Gravity.CENTER);
        status.setSingleLine(true);
        status.setEllipsize(TextUtils.TruncateAt.END);
        status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setVisibility(GONE);
        addView(status);
    }

    public void addButton(int icon, CharSequence name, Runnable action) {
        final ImageButton button = new ImageButton(getContext());
        button.setPadding(0, 0, 0, 0);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setImageResource(icon);
        button.setContentDescription(name);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // a long tap shows the name of the button
            button.setTooltipText(name);
        }
        button.setOnClickListener(v -> action.run());
        buttons.add(button);
        addView(button);
    }

    public void setColors(int icon, int selector) {
        for (ImageButton button : buttons) {
            button.setColorFilter(new PorterDuffColorFilter(icon, PorterDuff.Mode.SRC_IN));
            button.setBackground(Theme.createSelectorDrawable(selector));
        }
        status.setTextColor(icon);
    }

    /** @param text the state of the connection, or null when there is nothing to tell. */
    public void setStatus(CharSequence text) {
        if (text != null) {
            status.setText(text);
        }
        status.setVisibility(text != null ? VISIBLE : GONE);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // the menu with the search is measured before
        final int menuWidth = actionBar.menu != null && actionBar.menu.getVisibility() != GONE ? actionBar.menu.getMeasuredWidth() + dp(MENU_MARGIN) : 0;
        final int available = Math.max(0, MeasureSpec.getSize(widthMeasureSpec) - menuWidth - dp(LEFT_MARGIN));
        final int count = Math.max(1, buttons.size());
        final int buttonWidth = Math.min(dp(MAX_BUTTON_WIDTH), available / count);
        final int height = ActionBar.getCurrentActionBarHeight();
        for (ImageButton button : buttons) {
            button.measure(exactly(buttonWidth), exactly(height));
        }
        status.measure(exactly(buttonWidth * count), exactly(dp(STATUS_HEIGHT)));
        setMeasuredDimension(dp(LEFT_MARGIN) + buttonWidth * count, height);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int x = dp(LEFT_MARGIN);
        status.layout(x, b - t - status.getMeasuredHeight(), x + status.getMeasuredWidth(), b - t);
        for (View button : buttons) {
            button.layout(x, 0, x + button.getMeasuredWidth(), button.getMeasuredHeight());
            x += button.getMeasuredWidth();
        }
    }

    private static int exactly(int size) {
        return MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
    }
}
