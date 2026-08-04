package com.example.budgettracker;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.method.PasswordTransformationMethod;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class AuthActivity extends AppCompatActivity {

    private TextInputLayout tilFullName, tilEmail, tilPassword;
    private TextInputEditText etFullName, etEmail, etPassword;
    private MaterialButton btnContinue, btnGoogle, btnFacebook;
    private MaterialButtonToggleGroup toggleGroupAuth;
    private Chip chipOffline;
    private TextView tvFooter, tvForgotPassword, tvHelperText, tvShowDetails;
    private ImageView ivLock;
    private CircularProgressIndicator progressAuth;
    private View layoutPasswordToggle;

    private boolean isLoginMode = false;
    private boolean isPasswordVisible = false;
    private FirebaseAuth mAuth;
    private GoogleSignInClient mGoogleSignInClient;
    private ConnectivityManager.NetworkCallback networkCallback;

    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null) {
                            firebaseAuthWithGoogle(account.getIdToken());
                        }
                    } catch (ApiException e) {
                        setLoading(false);
                        Toast.makeText(this, "Google Sign-In failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                } else {
                    setLoading(false);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        mAuth = FirebaseAuth.getInstance();

        // 1. SESSION CHECK (Auto-Login)
        if (mAuth.getCurrentUser() != null) {
            navigateToMain();
            return;
        }

        setContentView(R.layout.activity_auth);

        configureGoogleSignIn();
        initializeViews();
        setupModeToggle();
        setupFooter();
        setupConnectivityMonitor();
        setupInputListeners();

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        btnContinue.setOnClickListener(v -> handleContinue());
        btnGoogle.setOnClickListener(v -> signInWithGoogle());
        tvForgotPassword.setOnClickListener(v -> resetPassword());
    }

    private void configureGoogleSignIn() {
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        mGoogleSignInClient = GoogleSignIn.getClient(this, gso);
    }

    private void initializeViews() {
        tilFullName = findViewById(R.id.tilFullName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etFullName = findViewById(R.id.etFullName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnContinue = findViewById(R.id.btnContinue);
        btnGoogle = findViewById(R.id.btnGoogle);
        btnFacebook = findViewById(R.id.btnFacebook);
        toggleGroupAuth = findViewById(R.id.toggleGroupAuth);
        chipOffline = findViewById(R.id.chipOffline);
        tvFooter = findViewById(R.id.tvFooter);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvHelperText = findViewById(R.id.tvHelperText);
        tvShowDetails = findViewById(R.id.tvShowDetails);
        ivLock = findViewById(R.id.ivLock);
        layoutPasswordToggle = findViewById(R.id.layoutPasswordToggle);
        progressAuth = findViewById(R.id.progressAuth);

        layoutPasswordToggle.setOnClickListener(v -> togglePasswordVisibility());

        // DEFAULT STATE
        switchToSignUpMode();
    }

    private void togglePasswordVisibility() {
        isPasswordVisible = !isPasswordVisible;
        if (isPasswordVisible) {
            etPassword.setTransformationMethod(null);
            tvShowDetails.setText("hide Details");
        } else {
            etPassword.setTransformationMethod(new android.text.method.PasswordTransformationMethod());
            tvShowDetails.setText("show Details");
        }
        // Move cursor to end
        etPassword.setSelection(etPassword.getText().length());
    }

    private void setupModeToggle() {
        toggleGroupAuth.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                clearErrors();
                if (checkedId == R.id.btnLoginMode) {
                    switchToLoginMode();
                } else {
                    switchToSignUpMode();
                }
            }
        });
    }

    private void switchToLoginMode() {
        isLoginMode = true;
        tilFullName.setVisibility(View.GONE);
        tvForgotPassword.setVisibility(View.VISIBLE);
        tvHelperText.setText("Log in to your PeraKo account to sync your financial data.");
        btnContinue.setText("Log In");
        updateFooterText("Don't have an account? Sign Up");
    }

    private void switchToSignUpMode() {
        isLoginMode = false;
        tilFullName.setVisibility(View.VISIBLE);
        tvForgotPassword.setVisibility(View.GONE);
        tvHelperText.setText("Create your free PeraKo account to start managing your finances effortlessly.");
        btnContinue.setText("Continue");
        updateFooterText("Already have an account? Log In");
    }

    private void setupFooter() {
        tvFooter.setMovementMethod(LinkMovementMethod.getInstance());
        updateFooterText("Already have an account? Log In");
    }

    private void updateFooterText(String text) {
        SpannableString ss = new SpannableString(text);
        int startIndex = text.indexOf("Log In");
        if (startIndex == -1) startIndex = text.indexOf("Sign Up");

        if (startIndex != -1) {
            ClickableSpan clickableSpan = new ClickableSpan() {
                @Override
                public void onClick(@NonNull View widget) {
                    if (isLoginMode) {
                        toggleGroupAuth.check(R.id.btnSignUpMode);
                    } else {
                        toggleGroupAuth.check(R.id.btnLoginMode);
                    }
                }
                @Override
                public void updateDrawState(@NonNull TextPaint ds) {
                    super.updateDrawState(ds);
                    ds.setUnderlineText(false);
                    ds.setColor(ContextCompat.getColor(AuthActivity.this, R.color.primary_light));
                    ds.setFakeBoldText(true);
                }
            };
            ss.setSpan(clickableSpan, startIndex, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tvFooter.setText(ss);
    }

    private void setupInputListeners() {
        TextWatcher tw = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { clearErrors(); }
        };
        etEmail.addTextChangedListener(tw);
        etPassword.addTextChangedListener(tw);
        etFullName.addTextChangedListener(tw);
    }

    private void handleContinue() {
        clearErrors();

        // STRICT SEQUENTIAL VALIDATION PATHS
        
        // PATH A: EMAIL (Gatekeeper)
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Email Address is required");
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Invalid Email Address format");
            return;
        }

        // PATH B: PASSWORD (Independent)
        String password = etPassword.getText() != null ? etPassword.getText().toString() : "";
        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("Password is required");
            return;
        }
        if (password.length() < 6) {
            tilPassword.setError("Password must be at least 6 characters");
            return;
        }

        // PATH C: NAME (Sign Up only)
        String fullName = "";
        if (!isLoginMode) {
            fullName = etFullName.getText() != null ? etFullName.getText().toString().trim() : "";
            if (TextUtils.isEmpty(fullName)) {
                tilFullName.setError("Full Name is required");
                return;
            }
        }

        setLoading(true);

        if (isLoginMode) {
            performLogin(email, password);
        } else {
            performSignUp(fullName, email, password);
        }
    }

    private void clearErrors() {
        tilFullName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
    }

    private void setLoading(boolean isLoading) {
        btnContinue.setEnabled(!isLoading);
        btnContinue.setText(isLoading ? "" : (isLoginMode ? "Log In" : "Continue"));
        progressAuth.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        btnGoogle.setEnabled(!isLoading);
        btnFacebook.setEnabled(!isLoading);
        toggleGroupAuth.setEnabled(!isLoading);
        
        if (!isLoading) {
            checkInitialConnectivity();
        }
    }

    private void performLogin(String email, String password) {
        mAuth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> navigateToMain())
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(AuthActivity.this, "Login Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void performSignUp(String name, String email, String password) {
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        initializeUserDocument(user.getUid(), name);
                    } else {
                        navigateToMain();
                    }
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(AuthActivity.this, "Sign Up Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void initializeUserDocument(String uid, String name) {
        Map<String, Object> userData = new HashMap<>();
        userData.put("name", name);
        userData.put("balance", 0.0);
        
        FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(userData, SetOptions.merge())
                .addOnCompleteListener(task -> {
                    Toast.makeText(AuthActivity.this, "Account created successfully", Toast.LENGTH_SHORT).show();
                    navigateToMain();
                });
    }

    private void signInWithGoogle() {
        setLoading(true);
        Intent signInIntent = mGoogleSignInClient.getSignInIntent();
        googleSignInLauncher.launch(signInIntent);
    }

    private void firebaseAuthWithGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        mAuth.signInWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        initializeUserDocument(user.getUid(), user.getDisplayName());
                    } else {
                        navigateToMain();
                    }
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(AuthActivity.this, "Google Auth Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void resetPassword() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Enter your email first");
            return;
        }

        mAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> Toast.makeText(AuthActivity.this, "Reset link sent to your email", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(AuthActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void setupConnectivityMonitor() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return;

        NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(@NonNull Network network) { runOnUiThread(() -> setOnlineState(true)); }
            @Override public void onLost(@NonNull Network network) { runOnUiThread(() -> setOnlineState(false)); }
        };

        cm.registerNetworkCallback(request, networkCallback);
        checkInitialConnectivity();
    }

    private void checkInitialConnectivity() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
            setOnlineState(caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET));
        }
    }

    private void setOnlineState(boolean isOnline) {
        if (isOnline) {
            chipOffline.setVisibility(View.GONE);
            if (progressAuth.getVisibility() != View.VISIBLE) {
                btnContinue.setEnabled(true);
                btnContinue.setAlpha(1.0f);
            }
        } else {
            chipOffline.setVisibility(View.VISIBLE);
            btnContinue.setEnabled(false);
            btnContinue.setAlpha(0.5f);
        }
    }

    private void navigateToMain() {
        startActivity(new Intent(AuthActivity.this, MainActivity.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (networkCallback != null) {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) cm.unregisterNetworkCallback(networkCallback);
        }
    }
}