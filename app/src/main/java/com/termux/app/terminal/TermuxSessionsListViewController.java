package com.termux.app.terminal;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.util.List;

public class TermuxSessionsListViewController extends ArrayAdapter<TermuxSession> implements AdapterView.OnItemClickListener, AdapterView.OnItemLongClickListener {

    final TermuxActivity mActivity;

    public TermuxSessionsListViewController(TermuxActivity activity, List<TermuxSession> sessionList) {
        super(activity.getApplicationContext(), R.layout.item_terminal_sessions_list, sessionList);
        this.mActivity = activity;
    }

    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        View sessionRowView = convertView;
        if (sessionRowView == null) {
            LayoutInflater inflater = mActivity.getLayoutInflater();
            sessionRowView = inflater.inflate(R.layout.item_terminal_sessions_list, parent, false);
        }

        TextView nameView = sessionRowView.findViewById(R.id.session_name);
        TextView titleView = sessionRowView.findViewById(R.id.session_title);
        TextView statusView = sessionRowView.findViewById(R.id.session_status);
        ImageView statusDotView = sessionRowView.findViewById(R.id.session_status_dot);

        TerminalSession sessionAtRow = getItem(position).getTerminalSession();
        if (sessionAtRow == null) {
            nameView.setText("null session");
            titleView.setVisibility(View.GONE);
            statusView.setVisibility(View.GONE);
            statusDotView.setVisibility(View.GONE);
            return sessionRowView;
        }
        statusDotView.setVisibility(View.VISIBLE);

        String name = sessionAtRow.mSessionName;
        nameView.setText(TextUtils.isEmpty(name) ? mActivity.getString(R.string.session_default_name, position + 1) : name);

        String title = sessionAtRow.getTitle();
        titleView.setText(title);
        titleView.setVisibility(TextUtils.isEmpty(title) ? View.GONE : View.VISIBLE);

        // The dot shows the state; only a failed session also gets a label.
        int statusColor;
        statusView.setVisibility(View.GONE);
        if (sessionAtRow.isRunning()) {
            statusColor = R.color.rt_running;
            statusDotView.setContentDescription(mActivity.getString(R.string.session_status_running));
        } else if (sessionAtRow.getExitStatus() == 0) {
            statusColor = R.color.rt_finished;
            statusDotView.setContentDescription(mActivity.getString(R.string.session_status_finished));
        } else {
            statusColor = R.color.rt_failed;
            statusView.setText(mActivity.getString(R.string.session_status_failed, sessionAtRow.getExitStatus()));
            statusView.setVisibility(View.VISIBLE);
            statusDotView.setContentDescription(null);
        }
        statusDotView.setColorFilter(ContextCompat.getColor(mActivity, statusColor));

        return sessionRowView;
    }

    @Override
    public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
        TermuxSession clickedSession = getItem(position);
        mActivity.getTermuxTerminalSessionClient().setCurrentSession(clickedSession.getTerminalSession());
        mActivity.getDrawer().closeDrawers();
    }

    @Override
    public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
        final TermuxSession selectedSession = getItem(position);
        mActivity.getTermuxTerminalSessionClient().renameSession(selectedSession.getTerminalSession());
        return true;
    }

}
