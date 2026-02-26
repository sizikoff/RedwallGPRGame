package com.amicus.redwallgprgame;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.List;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MessageViewHolder> {
    private List<Message> messages;

    public MessageAdapter(List<Message> messages) {
        this.messages = messages;
    }

    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_message, parent, false);
        return new MessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {
        Message message = messages.get(position);
        holder.name.setText(message.getName());
        holder.message.setText(message.getMessage());

        boolean isUser = message.getAvatarUrl() == R.drawable.ic_launcher_foreground;
        if (isUser) {
            holder.row.setGravity(android.view.Gravity.END);
            holder.avatar.setVisibility(View.GONE);
            holder.name.setVisibility(View.GONE);
            holder.bubble.setBackgroundResource(R.drawable.bg_bubble_user);
        } else {
            holder.row.setGravity(android.view.Gravity.START);
            holder.avatar.setVisibility(View.VISIBLE);
            holder.name.setVisibility(View.VISIBLE);
            holder.bubble.setBackgroundResource(R.drawable.bg_bubble_bot);
        }

        // Подгружаем аватарку, например, с помощью Glide или Picasso
        if (!isUser) {
            Glide.with(holder.itemView.getContext())
                    .load(message.getAvatarUrl())
                    .into(holder.avatar);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    public void updateMessages(List<Message> newMessages) {
        this.messages = newMessages;
        notifyDataSetChanged(); // Уведомляем RecyclerView об изменениях
    }

    static class MessageViewHolder extends RecyclerView.ViewHolder {
        TextView name, message;
        ImageView avatar;
        LinearLayout row;
        LinearLayout bubble;

        public MessageViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.text_name);
            message = itemView.findViewById(R.id.text_message);
            avatar = itemView.findViewById(R.id.image_avatar);
            row = itemView.findViewById(R.id.message_row);
            bubble = itemView.findViewById(R.id.bubble);
        }

    }
}
