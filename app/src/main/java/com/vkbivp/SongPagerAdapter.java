package com.vkbivp;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class SongPagerAdapter extends RecyclerView.Adapter<SongPagerAdapter.ViewHolder> {

    private List<Song> songList;
    private OnDownloadClickListener downloadListener;

    public interface OnDownloadClickListener {
        void onDownloadClick(int position);
    }

    public SongPagerAdapter(List<Song> songList, OnDownloadClickListener listener) {
        this.songList = songList;
        this.downloadListener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_song_page, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Song song = songList.get(position);
        holder.tvName.setText(song.getName());
        holder.btnDownload.setText(song.isDownloaded() ? "已下载" : "下载");
        holder.btnDownload.setEnabled(!song.isDownloaded());
        holder.btnDownload.setOnClickListener(v -> downloadListener.onDownloadClick(position));
    }

    @Override
    public int getItemCount() {
        return songList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName;
        Button btnDownload;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_page_song_name);
            btnDownload = itemView.findViewById(R.id.btn_page_download);
        }
    }
}