package au.com.bedtimecharge;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Screen {
    static final int BACKGROUND = Color.rgb(16, 25, 35);
    static final int PANEL = Color.rgb(32, 48, 62);
    static final int TEXT = Color.rgb(244, 249, 251);
    static final int MUTED = Color.rgb(180, 199, 210);
    static final int GREEN = Color.rgb(165, 243, 207);

    private Screen() {}

    static int dp(Context context, int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }

    static LinearLayout column(Context context, int padding) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        int edge = dp(context, padding);
        column.setPadding(edge, edge, edge, edge);
        return column;
    }

    static TextView text(Context context, String label, int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextColor(color);
        view.setTextSize(size);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return view;
    }

    static Button button(Context context, String label, boolean primary, View.OnClickListener action) {
        Button button = new Button(context);
        button.setAllCaps(false);
        button.setText(label);
        button.setTextColor(primary ? BACKGROUND : TEXT);
        button.setTextSize(16);
        button.setMinimumHeight(dp(context, 48));
        button.setMinHeight(dp(context, 48));
        button.setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 8));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x388FA6AC),
                rounded(context, primary ? GREEN : PANEL), null));
        button.setOnClickListener(action);
        return button;
    }

    static GradientDrawable rounded(Context context, int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(context, 16));
        return shape;
    }

    static void add(LinearLayout column, View view, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(column.getContext(), gap);
        column.addView(view, params);
    }
}
