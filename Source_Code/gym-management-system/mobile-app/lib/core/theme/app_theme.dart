import 'package:flutter/material.dart';

abstract final class AppTheme {
  static const primary = Color(0xFF1768F7);
  static const background = Color(0xFFF9F7FF);

  static final light = ThemeData(
    useMaterial3: true,
    scaffoldBackgroundColor: background,
    colorScheme: ColorScheme.fromSeed(seedColor: primary),
  );
}
