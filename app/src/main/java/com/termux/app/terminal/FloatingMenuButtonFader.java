package com.termux.app.terminal;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;

import com.termux.terminal.TerminalEmulator;
import com.termux.view.TerminalView;

/**
 * Makes a button that floats over the terminal see-through while there is text under it, so the text
 * stays readable. The button stays clickable.
 */
public class FloatingMenuButtonFader implements ViewTreeObserver.OnPreDrawListener {

    static final float ALPHA_OVER_TEXT = 0.3f;

    private final TerminalView mTerminalView;
    private final View mButton;

    public FloatingMenuButtonFader(TerminalView terminalView, View button) {
        mTerminalView = terminalView;
        mButton = button;
    }

    /** Check before every frame, which covers output, scrolling, resizing and session switches. */
    @Override
    public boolean onPreDraw() {
        float alpha = isTextUnderButton() ? ALPHA_OVER_TEXT : 1f;
        if (mButton.getAlpha() != alpha) mButton.setAlpha(alpha);
        return true;
    }

    private boolean isTextUnderButton() {
        TerminalEmulator emulator = mTerminalView.mEmulator;
        if (emulator == null || mButton.getWidth() == 0) return false;

        // Both views share a parent, so the button's position is relative to the terminal.
        int[] start = cellAt(mButton.getLeft() - mTerminalView.getLeft(), mButton.getTop() - mTerminalView.getTop());
        int[] end = cellAt(mButton.getRight() - mTerminalView.getLeft() - 1, mButton.getBottom() - mTerminalView.getTop() - 1);
        // Row by row, as a selection over several rows would take whole rows in between.
        for (int row = start[1]; row <= end[1]; row++) {
            String text = emulator.getSelectedText(Math.max(0, start[0]), row, end[0], row);
            if (!text.trim().isEmpty()) return true;
        }
        return false;
    }

    /** The column and row of the terminal cell at a point of the terminal view. */
    private int[] cellAt(int x, int y) {
        MotionEvent event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0);
        int[] columnAndRow = mTerminalView.getColumnAndRow(event, true);
        event.recycle();
        return columnAndRow;
    }

}
