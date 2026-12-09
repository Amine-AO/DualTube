package net.umnia.dualtube;

import android.view.View;
import android.widget.TextView;

import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.ChatItemMessage;
import com.stfalcon.chatkit.commons.ImageLoader;
import com.stfalcon.chatkit.messages.MessageHolders;
import com.stfalcon.chatkit.messages.MessagesListAdapter;

/** SmartTube's comment list, with a card per comment as the official app has them. */
public final class CommentCards {
    public static MessagesListAdapter<ChatItemMessage> adapter(View dialog, String senderId, ImageLoader loader) {
        TextView title = dialog.findViewById(R.id.decor_title);
        if (title != null) {
            title.setText(R.string.dualtube_panel_comments);
        }

        MessageHolders holders = new MessageHolders()
                .setIncomingTextConfig(Card.class, R.layout.dualtube_comment);
        return new MessagesListAdapter<>(senderId, holders, loader);
    }

    public static class Card extends MessageHolders.BaseIncomingMessageViewHolder<ChatItemMessage> {
        public Card(View itemView, Object payload) {
            super(itemView, payload);
        }

        @Override
        public void onBind(ChatItemMessage message) {
            super.onBind(message); // the picture
            CommentItem comment = message.getCommentItem();

            String date = comment == null ? null : comment.getPublishedDate();
            String name = comment == null ? null : comment.getAuthorName();
            set(R.id.dualtube_comment_name, name == null || date == null ? name : name + " • " + date);
            set(R.id.messageText, comment == null || comment.getMessage() == null
                    ? message.getText() : comment.getMessage());

            TextView likes = itemView.findViewById(R.id.dualtube_comment_likes);
            likes.setCompoundDrawablesRelativeWithIntrinsicBounds(comment != null && comment.isLiked()
                    ? R.drawable.dualtube_comment_liked : R.drawable.dualtube_comment_like, 0, 0, 0);
            set(R.id.dualtube_comment_likes, comment == null ? null
                    : comment.getLikeCount() != null ? comment.getLikeCount() : comment.isLiked() ? " " : null);
            String replies = comment == null ? null : comment.getReplyCount();
            set(R.id.dualtube_comment_replies, replies == null ? null : replies.trim().split("[\\s\\u00a0]+")[0]);
        }

        private void set(int id, CharSequence text) {
            TextView view = itemView.findViewById(id);
            view.setText(text);
            view.setVisibility(text == null || text.length() == 0 ? View.GONE : View.VISIBLE);
        }
    }
}
