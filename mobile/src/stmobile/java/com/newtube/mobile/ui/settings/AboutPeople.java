package com.newtube.mobile.ui.settings;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/** FHTUBE(about): the projects this app is built on (GPL-3.0, MIT and Apache-2.0 credits). */
final class AboutPeople {
    private AboutPeople() {
    }

    static SettingsPages.Page contributors(Context context) {
        List<SettingsRow> rows = new ArrayList<>();
        rows.add(person("yashoncode", context.getString(R.string.mobile_about_credit_meetube)));
        rows.add(person("yuliskov", context.getString(R.string.mobile_about_credit_smarttube)));
        rows.add(person("aleixrodriala", context.getString(R.string.mobile_about_credit_newtube)));
        rows.add(person("Kyant0", context.getString(R.string.mobile_about_credit_backdrop)));
        rows.add(person("jaakkopasanen", context.getString(R.string.mobile_about_credit_autoeq)));
        return new SettingsPages.Page(context.getString(R.string.mobile_about_contributors_built_on), rows);
    }

    private static SettingsRow person(String login, String what) {
        return SettingsRow.custom(login, (parent, page) ->
                personView(parent, login, "https://github.com/" + login + ".png?size=96", what));
    }

    private static View personView(ViewGroup parent, String login, String avatar, CharSequence what) {
        Context context = parent.getContext();
        View row = LayoutInflater.from(context).inflate(R.layout.item_mobile_about_person, parent, false);
        ((TextView) row.findViewById(R.id.about_person_name)).setText(login);
        ((TextView) row.findViewById(R.id.about_person_what)).setText(what);
        Glide.with(context).load(avatar).circleCrop().into((ImageView) row.findViewById(R.id.about_person_avatar));
        row.setOnClickListener(v -> Utils.openLinkExt(context, "https://github.com/" + login));
        return row;
    }
}
