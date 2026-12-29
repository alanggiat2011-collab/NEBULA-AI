package com.example.aihomework;
import android.content.Context;
import android.content.SharedPreferences;

/** Local session cache only; every protected API request is still verified by Worker. */
public final class SessionManager {
 private static final String PREF="nebula_token_session";
 private static volatile String transientToken="";
 private static volatile String transientAccount="";
 private SessionManager(){}
 public static void save(Context c,String token,String account){ save(c, token, account, true); }
 public static void save(Context c,String token,String account,boolean remember){
  if(remember){
   transientToken=""; transientAccount="";
   c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putString("token",token).putString("account",account).putBoolean("logged_in",true).apply();
  }else{
   c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().clear().apply();
   transientToken=token; transientAccount=account;
  }
 }
 public static boolean isLoggedIn(Context c){
  if(transientToken!=null && transientToken.length()>0) return true;
  SharedPreferences p=c.getSharedPreferences(PREF,Context.MODE_PRIVATE);
  return p.getBoolean("logged_in",false)&&p.getString("token","").length()>0;
 }
 public static String token(Context c){
  if(transientToken!=null && transientToken.length()>0) return transientToken;
  return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getString("token","");
 }
 public static String account(Context c){
  if(transientAccount!=null && transientAccount.length()>0) return transientAccount;
  return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getString("account","");
 }
 public static void logout(Context c){
  transientToken=""; transientAccount="";
  c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().clear().apply();
 }
}
