package com.termux.app.terminal;

import android.annotation.SuppressLint;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;

import com.google.android.material.color.MaterialColors;
import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TermuxSessionsListViewController extends ArrayAdapter<TermuxSession> implements AdapterView.OnItemClickListener, AdapterView.OnItemLongClickListener {

    private static final Set<String> PINNED = new HashSet<>();

    final TermuxActivity mActivity;

    final StyleSpan boldSpan = new StyleSpan(Typeface.BOLD);
    final StyleSpan italicSpan = new StyleSpan(Typeface.ITALIC);

    public TermuxSessionsListViewController(TermuxActivity activity, List<TermuxSession> sessionList) {
        super(activity.getApplicationContext(), R.layout.item_terminal_sessions_list, sessionList);
        this.mActivity = activity;
    }

    @SuppressLint("SetTextI18n")
    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        View sessionRowView = convertView;
        if (sessionRowView == null) {
            LayoutInflater inflater = mActivity.getLayoutInflater();
            sessionRowView = inflater.inflate(R.layout.item_terminal_sessions_list, parent, false);
        }

        TextView sessionTitleView = sessionRowView.findViewById(R.id.session_title);

        TerminalSession sessionAtRow = getItem(position).getTerminalSession();
        if (sessionAtRow == null) {
            sessionTitleView.setText("null session");
            return sessionRowView;
        }

        String name = sessionAtRow.mSessionName;
        String sessionTitle = sessionAtRow.getTitle();

        String numberPart = "[" + (position + 1) + "] ";
        String sessionNamePart = (TextUtils.isEmpty(name) ? "" : name);
        String sessionTitlePart = (TextUtils.isEmpty(sessionTitle) ? "" : ((sessionNamePart.isEmpty() ? "" : "\n") + sessionTitle));

        String fullSessionTitle = numberPart + sessionNamePart + sessionTitlePart;
        SpannableString fullSessionTitleStyled = new SpannableString(fullSessionTitle);
        fullSessionTitleStyled.setSpan(boldSpan, 0, numberPart.length() + sessionNamePart.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        fullSessionTitleStyled.setSpan(italicSpan, numberPart.length() + sessionNamePart.length(), fullSessionTitle.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        sessionTitleView.setText(fullSessionTitleStyled);

        if (PINNED.contains(sessionAtRow.mHandle)) {
            sessionTitleView.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_pin, 0, 0, 0);
            sessionTitleView.setCompoundDrawablePadding(Math.round(8 * mActivity.getResources().getDisplayMetrics().density));
            sessionTitleView.setCompoundDrawableTintList(ColorStateList.valueOf(
                MaterialColors.getColor(sessionTitleView, androidx.appcompat.R.attr.colorPrimary)));
        } else {
            sessionTitleView.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0);
        }

        boolean sessionRunning = sessionAtRow.isRunning();

        if (sessionRunning) {
            sessionTitleView.setPaintFlags(sessionTitleView.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            sessionTitleView.setPaintFlags(sessionTitleView.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        // Material 3 navigation item colors: activated (current) session uses onSecondaryContainer,
        // others onSurfaceVariant and sessions that exited with an error use the error color.
        int defaultColor = MaterialColors.getColor(sessionTitleView, com.google.android.material.R.attr.colorOnSurfaceVariant);
        int activatedColor = MaterialColors.getColor(sessionTitleView, com.google.android.material.R.attr.colorOnSecondaryContainer);
        if (!sessionRunning && sessionAtRow.getExitStatus() != 0) {
            defaultColor = activatedColor = MaterialColors.getColor(sessionTitleView, androidx.appcompat.R.attr.colorError);
        }
        sessionTitleView.setTextColor(new ColorStateList(
            new int[][]{new int[]{android.R.attr.state_activated}, new int[]{}},
            new int[]{activatedColor, defaultColor}));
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
        if (selectedSession == null) return true;
        final TerminalSession terminalSession = selectedSession.getTerminalSession();

        PopupMenu popupMenu = new PopupMenu(mActivity, view, Gravity.END);
        popupMenu.getMenuInflater().inflate(R.menu.menu_session_context, popupMenu.getMenu());
        popupMenu.setForceShowIcon(true);
        final boolean pinned = terminalSession != null && PINNED.contains(terminalSession.mHandle);
        popupMenu.getMenu().findItem(R.id.session_menu_pin).setTitle(pinned ? R.string.session_menu_unpin : R.string.session_menu_pin);
        popupMenu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.session_menu_pin) {
                togglePin(selectedSession);
                return true;
            } else if (item.getItemId() == R.id.session_menu_rename) {
                mActivity.getTermuxTerminalSessionClient().renameSession(terminalSession);
                return true;
            } else if (item.getItemId() == R.id.session_menu_export) {
                SessionExporter.show(mActivity, terminalSession);
                return true;
            } else if (item.getItemId() == R.id.session_menu_close) {
                mActivity.getTermuxTerminalSessionClient().closeSession(terminalSession);
                return true;
            }
            return false;
        });
        popupMenu.show();
        return true;
    }

    private void togglePin(TermuxSession session) {
        TerminalSession terminalSession = session.getTerminalSession();
        if (terminalSession == null) return;
        boolean pin = !PINNED.contains(terminalSession.mHandle);
        int index = 0;
        if (pin) {
            PINNED.add(terminalSession.mHandle);
        } else {
            PINNED.remove(terminalSession.mHandle);
            for (int i = 0; i < getCount(); i++) {
                TermuxSession other = getItem(i);
                if (other != session && other.getTerminalSession() != null && PINNED.contains(other.getTerminalSession().mHandle)) index++;
            }
        }
        setNotifyOnChange(false);
        remove(session);
        insert(session, index);
        notifyDataSetChanged();
        TerminalSession current = mActivity.getCurrentSession();
        if (current != null) mActivity.getTermuxTerminalSessionClient().checkAndScrollToSession(current);
    }

}
