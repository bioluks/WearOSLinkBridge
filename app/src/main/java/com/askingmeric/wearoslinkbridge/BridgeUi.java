package com.askingmeric.wearoslinkbridge;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

/** Native visual language shared with TailMate: forest accents and outlined surfaces. */
final class BridgeUi {
    private BridgeUi() { }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static LinearLayout screen(Activity activity) {
        activity.getWindow().setDecorFitsSystemWindows(false);
        LinearLayout root = column(activity);
        root.setBackgroundColor(activity.getColor(R.color.background));
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        activity.setContentView(root);
        WindowInsetsController controller = root.getWindowInsetsController();
        if (controller != null) {
            boolean dark = (activity.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            controller.setSystemBarsAppearance(dark ? 0 : light, light);
        }
        root.requestApplyInsets();
        return root;
    }

    static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    static TextView text(Context context, String value, int size, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(context.getColor(color));
        view.setPadding(0, dp(context, 4), 0, dp(context, 4));
        return view;
    }

    static GradientDrawable shape(Context context, int fill, boolean outlined) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(context.getColor(fill));
        shape.setCornerRadius(dp(context, 16));
        if (outlined) shape.setStroke(dp(context, 1), context.getColor(R.color.outline));
        return shape;
    }

    static LinearLayout section(LinearLayout parent, String title) {
        Context context = parent.getContext();
        TextView heading = text(context, title, 13, R.color.accent);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setAccessibilityHeading(true);
        heading.setPadding(dp(context, 4), dp(context, 20), dp(context, 4), dp(context, 12));
        parent.addView(heading);
        LinearLayout card = column(context);
        card.setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 16));
        card.setBackground(shape(context, R.color.surface, true));
        parent.addView(card, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    static Button button(LinearLayout parent, String value, boolean primary) {
        Context context = parent.getContext();
        Button button = new Button(context);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setMinHeight(dp(context, 48));
        button.setMinimumHeight(dp(context, 48));
        button.setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12));
        button.setTextColor(context.getColor(primary ? R.color.on_accent : R.color.accent));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(context.getColor(R.color.outline)),
                shape(context, primary ? R.color.accent : R.color.surface, !primary), null));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(context, 12);
        parent.addView(button, layout);
        return button;
    }

    static Spinner selector(Context context, String[] values) {
        Spinner spinner = new Spinner(context, Spinner.MODE_DROPDOWN);
        StateListDrawable states = new StateListDrawable();
        GradientDrawable focused = shape(context, R.color.surface, false);
        focused.setCornerRadius(dp(context, 10));
        focused.setStroke(dp(context, 2), context.getColor(R.color.accent));
        GradientDrawable idle = shape(context, R.color.surface, false);
        idle.setCornerRadius(dp(context, 10));
        idle.setStroke(dp(context, 1), context.getColor(R.color.control_outline));
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[]{}, idle);
        spinner.setBackground(new RippleDrawable(
                ColorStateList.valueOf(context.getColor(R.color.accent_surface)), states, null));
        spinner.setPadding(0, 0, 0, 0);
        spinner.setPopupBackgroundDrawable(shape(context, R.color.surface, true));
        spinner.setAdapter(options(context, values));
        return spinner;
    }

    static ArrayAdapter<String> options(Context context, String[] values) {
        return new ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, values) {
            @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                return option(position, recycled, false);
            }
            @Override public View getDropDownView(int position, View recycled, android.view.ViewGroup parent) {
                return option(position, recycled, true);
            }
            private View option(int position, View recycled, boolean dropdown) {
                TextView view = recycled instanceof TextView ? (TextView) recycled : new TextView(context);
                view.setText(getItem(position));
                view.setTextSize(16);
                view.setTextColor(context.getColor(R.color.on_surface));
                view.setBackgroundColor(dropdown ? context.getColor(R.color.surface) : android.graphics.Color.TRANSPARENT);
                view.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0,
                        dropdown ? 0 : R.drawable.ic_expand_more, 0);
                view.setCompoundDrawablePadding(dp(context, 16));
                view.setGravity(android.view.Gravity.CENTER_VERTICAL);
                view.setMinHeight(dp(context, 48));
                view.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
                return view;
            }
        };
    }
}
