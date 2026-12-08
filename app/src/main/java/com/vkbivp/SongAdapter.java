package com.vkbivp;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class SongAdapter extends RecyclerView.Adapter<SongAdapter.ViewHolder> {

    private List<Song> songList;
    private int currentIndex;
    private boolean isDarkMode;
    private View.OnClickListener listener;

    public SongAdapter(List<Song> songList, int currentIndex, boolean isDarkMode) {
        this.songList = songList;
        this.currentIndex = currentIndex;
        this.isDarkMode = isDarkMode;
    }

    public void setOnItemClickListener(View.OnClickListener listener) {
        this.listener = listener;
    }

    // ★ 新增：更新整个列表
    public void updateSongList(List<Song> newList) {
        this.songList = newList;
        notifyDataSetChanged();
    }

    public void updateCurrentIndex(int index) {
        this.currentIndex = index;
        notifyDataSetChanged();
    }

    public void updateDarkMode(boolean isDark) {
        this.isDarkMode = isDark;
        notifyDataSetChanged();
    }
    
    public void updateData(List<Song> newSongs) {
        this.songList = newSongs;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_song_selector, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Song song = songList.get(position);
        String displayText = song.getName();
        if (position == currentIndex) {
            displayText = "▶ " + displayText;
        }
        if (song.isDownloaded()) {
            displayText += " (已下载)";
        }
        holder.tvSongItem.setText(displayText);
        holder.tvSongItem.setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);
        holder.itemView.setBackgroundColor(isDarkMode ? Color.BLACK : Color.WHITE);
        holder.itemView.setTag(position);
        holder.itemView.setOnClickListener(listener);
        FontUtils.applyToViewTree(holder.itemView);
    }

    @Override
    public int getItemCount() {
        return songList != null ? songList.size() : 0;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvSongItem;
        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvSongItem = itemView.findViewById(R.id.tv_song_item);
        }
    }
}