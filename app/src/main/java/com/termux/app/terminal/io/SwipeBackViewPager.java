package com.termux.app.terminal.io;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.viewpager.widget.ViewPager;

import com.termux.R;

public class SwipeBackViewPager extends ViewPager {

    private final int mSlop;
    private float mDownX;
    private float mDownY;
    private float mLastX;
    private boolean mSwipingBack;

    public SwipeBackViewPager(Context context, AttributeSet attrs) {
        super(context, attrs);
        mSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (mSwipingBack) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = event.getX();
                mDownY = event.getY();
                break;
            case MotionEvent.ACTION_MOVE:
                if (getCurrentItem() != 1) break;
                float dx = event.getX() - mDownX;
                float dy = Math.abs(event.getY() - mDownY);
                View input = findViewById(R.id.terminal_toolbar_text_input);
                if (dx > mSlop && dx > dy && (input == null || !input.canScrollHorizontally(-1)) && beginFakeDrag()) {
                    mSwipingBack = true;
                    mLastX = event.getX();
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                break;
            default:
                break;
        }
        return super.onInterceptTouchEvent(event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!mSwipingBack) return super.onTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (isFakeDragging()) fakeDragBy(event.getX() - mLastX);
                mLastX = event.getX();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean back = event.getActionMasked() == MotionEvent.ACTION_UP && event.getX() - mDownX > getWidth() * 0.12f;
                if (isFakeDragging()) endFakeDrag();
                setCurrentItem(back ? 0 : 1, true);
                mSwipingBack = false;
                break;
            default:
                break;
        }
        return true;
    }
}
