package com.example.aihomework;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;

/** Activity trong suốt: xin quyền MediaProjection (kèm giải thích) hoặc chọn ảnh từ thư viện. */
public class CaptureActivity extends Activity {
    public static final String EXTRA_MODE = "mode";
    public static final String MODE_PROJECTION = "projection";
    public static final String MODE_GALLERY = "gallery";
    private static final int RC_PROJECTION = 1001;
    private static final int RC_GALLERY = 1002;

    private boolean resultSent;
    private boolean projectionMode;

    public static Intent intent(Context c, String mode) {
        Intent i = new Intent(c, CaptureActivity.class);
        i.putExtra(EXTRA_MODE, mode);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        projectionMode = !MODE_GALLERY.equals(getIntent().getStringExtra(EXTRA_MODE));
        if (b != null) {
            return;
        }
        if (projectionMode) {
            explainThenRequest();
        } else {
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.setType("image/*");
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            try {
                startActivityForResult(pick, RC_GALLERY);
            } catch (Exception e) {
                UiUtil.toast(this, "Không mở được thư viện ảnh.");
                finish();
            }
        }
    }

    private void explainThenRequest() {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
			.setTitle("Cho phép chụp màn hình?")
			.setMessage("NEBULA AI cần quyền ghi màn hình để chụp ảnh bài tập khi bạn chọn “Giải nhanh” trong menu nút nổi. "
                        + "Ảnh chỉ được gửi đến API để giải bài, không được lưu vào máy. "
                        + "Bạn có thể dừng bất cứ lúc nào từ thông báo.")
			.setPositiveButton("Tiếp tục", new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface d, int w) {
					requestProjection();
				}
			})
			.setNegativeButton("Hủy", new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface d, int w) {
					denied();
				}
			})
			.setOnCancelListener(new DialogInterface.OnCancelListener() {
				@Override
				public void onCancel(DialogInterface d) {
					denied();
				}
			})
			.show();
    }

    private void requestProjection() {
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        if (m == null) {
            denied();
            return;
        }
        try {
            startActivityForResult(m.createScreenCaptureIntent(), RC_PROJECTION);
        } catch (Exception e) {
            UiUtil.toast(this, "Thiết bị không hỗ trợ chụp màn hình: " + e.getMessage());
            denied();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == RC_PROJECTION) {
            if (res == RESULT_OK && data != null) {
                resultSent = true;
                Intent i = new Intent(this, CaptureService.class).setAction(CaptureService.ACTION_START);
                i.putExtra(CaptureService.EXTRA_CODE, res);
                i.putExtra(CaptureService.EXTRA_DATA, data);
                try {
                    if (Build.VERSION.SDK_INT >= 26) {
                        startForegroundService(i);
                    } else {
                        startService(i);
                    }
                } catch (Exception e) {
                    UiUtil.toast(this, "Lỗi khởi động dịch vụ chụp: " + e.getMessage());
                    FloatingService.start(this, FloatingService.ACTION_CAPTURE_DENIED);
                }
                finish();
            } else {
                denied();
            }
        } else if (req == RC_GALLERY) {
            if (res == RESULT_OK && data != null && data.getData() != null) {
                final Uri uri = data.getData();
                final Context app = getApplicationContext();
                GroqApiClient.IO.execute(new Runnable() {
						@Override
						public void run() {
							try {
								Bitmap b = ImageUtil.decodeUri(app, uri, 1600);
								FloatingService.galleryBitmap = b;
								FloatingService.start(app, FloatingService.ACTION_SOLVE_GALLERY);
							} catch (Exception e) {
								GroqApiClient.MAIN.post(new Runnable() {
										@Override
										public void run() {
											UiUtil.toast(app, "Không đọc được ảnh đã chọn.");
										}
									});
							}
						}
					});
            }
            finish();
        }
    }

    private void denied() {
        if (!resultSent) {
            resultSent = true;
            FloatingService.start(this, FloatingService.ACTION_CAPTURE_DENIED);
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        if (projectionMode && !resultSent && isFinishing()) {
            resultSent = true;
            FloatingService.start(getApplicationContext(), FloatingService.ACTION_CAPTURE_DENIED);
        }
        super.onDestroy();
    }
}

