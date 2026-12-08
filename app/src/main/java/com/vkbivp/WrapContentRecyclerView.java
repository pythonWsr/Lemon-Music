package com.vkbivp;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

/**
 * 用于 NestedScrollView 内部的 RecyclerView：
 * 重写测量，把高度约束放宽为“不超过一个很大的 AT_MOST 值”，让 RecyclerView
 * 按全部条目内容求和高度，而不是被父容器剩余空间撑满，从而消除分区间大段空白。
 */
public class WrapContentRecyclerView extends RecyclerView {

    public WrapContentRecyclerView(Context context) {
        super(context);
    }

    public WrapContentRecyclerView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public WrapContentRecyclerView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int wrapHeight = View.MeasureSpec.makeMeasureSpec(Integer.MAX_VALUE >> 2, View.MeasureSpec.AT_MOST);
        super.onMeasure(widthSpec, wrapHeight);
    }
}
