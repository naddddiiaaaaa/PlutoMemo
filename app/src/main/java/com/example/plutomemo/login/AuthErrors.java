package com.example.plutomemo.login;

import com.example.plutomemo.R;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;

/** Turns raw Firebase errors into short, friendly messages. */
public class AuthErrors {

    public static String friendly(Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "No internet connection. Please try again.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "An account with this email already exists.";
        }
        if (e instanceof FirebaseAuthInvalidUserException
                || e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Incorrect email or password.";
        }
        return "Something went wrong. Please try again.";
    }
}
