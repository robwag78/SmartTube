package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import com.liskovsoft.smartyoutubetv2.common.R;
import android.widget.Toast;

public final class TubeFlowImportActivity extends Activity {
    private static final int PICK_DOCUMENT = 1;
    private static final String STATE_DOCUMENT = "document";
    private Uri document;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            document = state.getParcelable(STATE_DOCUMENT);
            if (document != null) {
                confirmImport();
            }
            return;
        }

        // The single-instance BrowseActivity cannot receive the external picker's result.
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json");
        try {
            startActivityForResult(picker, PICK_DOCUMENT);
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, "No TV file picker available for JSON files.", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_DOCUMENT) {
            return;
        }
        if (resultCode != RESULT_OK || data == null) {
            finish();
            return;
        }
        document = data.getData();
        if (document == null && data.getClipData() != null && data.getClipData().getItemCount() > 0) {
            document = data.getClipData().getItemAt(0).getUri();
        }
        if (document == null) {
            Toast.makeText(this, R.string.mirutube_group_import_no_file, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        confirmImport();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putParcelable(STATE_DOCUMENT, document);
    }

    private void confirmImport() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.mirutube_group_import_title)
                .setMessage(R.string.mirutube_group_import_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (confirmation, button) ->
                        AppDialogUtil.importTubeFlowDocument(this, document))
                .create();
        dialog.setOnDismissListener(confirmation -> finish());
        dialog.show();
    }
}
