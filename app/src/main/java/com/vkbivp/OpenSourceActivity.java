package com.vkbivp;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Arrays;
import java.util.List;

public class OpenSourceActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_open_source);

        RecyclerView recyclerView = findViewById(R.id.recycler_open_source);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        List<Library> libraries = getLibraries();
        LibraryAdapter adapter = new LibraryAdapter(libraries);
        recyclerView.setAdapter(adapter);
    }

    private List<Library> getLibraries() {
        return Arrays.asList(
            new Library(
                "AndroidX AppCompat",
                "1.6.1",
                "提供向后兼容的现代 Android UI 组件和主题",
                "https://developer.android.com/jetpack/androidx/releases/appcompat"
            ),
            new Library(
                "Material Design Components",
                "1.14.0",
                "Google Material Design 官方组件库，包含 MaterialButton、CardView、Slider 等",
                "https://github.com/material-components/material-components-android"
            ),
            new Library(
                "AndroidX ConstraintLayout",
                "2.1.4",
                "强大的布局编辑器，用扁平视图层次构建复杂界面",
                "https://github.com/androidx/constraintlayout"
            ),
            new Library(
                "AndroidX ViewPager2",
                "1.0.0",
                "现代且灵活的滑动页面容器，支持 Fragment 和 RTL",
                "https://developer.android.com/jetpack/androidx/releases/viewpager2"
            ),
            new Library(
                "AndroidX RecyclerView",
                "1.3.0",
                "高效显示大型数据集合的滚动列表控件",
                "https://developer.android.com/jetpack/androidx/releases/recyclerview"
            ),
            new Library(
                "AndroidX Fragment",
                "1.6.1",
                "模块化 Activity 组件，支持 Fragment 管理和导航",
                "https://developer.android.com/jetpack/androidx/releases/fragment"
            ),
            new Library(
                "AndroidX Preference",
                "1.2.1",
                "提供设置界面的标准实现，与 SharedPreferences 无缝集成",
                "https://developer.android.com/jetpack/androidx/releases/preference"
            ),
            new Library(
                "AndroidX Core",
                "1.10.1",
                "核心实用工具，兼容不同 Android 版本的基础功能",
                "https://developer.android.com/jetpack/androidx/releases/core"
            )
        );
    }

    // 数据模型
    private static class Library {
        String name;
        String version;
        String description;
        String url;

        Library(String name, String version, String description, String url) {
            this.name = name;
            this.version = version;
            this.description = description;
            this.url = url;
        }
    }

    // 适配器
    private class LibraryAdapter extends RecyclerView.Adapter<LibraryAdapter.ViewHolder> {

        private List<Library> libraries;

        LibraryAdapter(List<Library> libraries) {
            this.libraries = libraries;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_library, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Library library = libraries.get(position);
            holder.tvName.setText(library.name);
            holder.tvVersion.setText(library.version);
            holder.tvDescription.setText(library.description);
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(library.url));
                startActivity(intent);
            });
            FontUtils.applyToViewTree(holder.itemView);
        }

        @Override
        public int getItemCount() {
            return libraries.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvVersion, tvDescription;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_lib_name);
                tvVersion = itemView.findViewById(R.id.tv_lib_version);
                tvDescription = itemView.findViewById(R.id.tv_lib_description);
            }
        }
    }
}