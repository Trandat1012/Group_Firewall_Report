import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:stomp_dart_client/stomp_dart_client.dart';

import '../../../core/config/app_config.dart';
import '../../auth/domain/auth_user.dart';
import '../../auth/presentation/providers/auth_provider.dart';
import '../../gym/domain/gym_models.dart';

class RealtimeNotificationEvent {
  const RealtimeNotificationEvent(this.notification, this.unreadCount);
  final AppNotification notification;
  final int unreadCount;
}

class NotificationSocketClient {
  NotificationSocketClient({
    required this.readAccessToken,
    required this.refreshAccessToken,
  });

  final Future<String?> Function() readAccessToken;
  final Future<String?> Function() refreshAccessToken;

  StompClient? _client;
  final _events = StreamController<RealtimeNotificationEvent>.broadcast();
  final _reconnected = StreamController<void>.broadcast();
  bool _connectedOnce = false;
  bool _connecting = false;

  Stream<RealtimeNotificationEvent> get events => _events.stream;
  Stream<void> get reconnected => _reconnected.stream;

  Future<String?> _ensureFreshToken() async {
    var token = await readAccessToken();
    if (token == null) return null;
    if (_isJwtExpiredOrExpiringSoon(token)) {
      token = await refreshAccessToken();
    }
    return token;
  }

  bool _isJwtExpiredOrExpiringSoon(String jwt) {
    try {
      final parts = jwt.split('.');
      if (parts.length != 3) return true;
      final payload =
          utf8.decode(base64Url.decode(base64Url.normalize(parts[1])));
      final map = jsonDecode(payload) as Map<String, dynamic>;
      final exp = (map['exp'] as num?)?.toInt();
      if (exp == null) return true;
      final nowSeconds = DateTime.now().millisecondsSinceEpoch ~/ 1000;
      return exp - nowSeconds <= 30;
    } catch (_) {
      return true;
    }
  }

  Future<void> connect({bool forceReconnect = false}) async {
    if (_connecting) return;
    if (!forceReconnect && _client != null && _client!.connected) {
      return;
    }
    _connecting = true;
    try {
      await disconnect();
      final initialToken = await _ensureFreshToken();
      if (initialToken == null) return;

      final connectHeaders = <String, String>{
        'Authorization': 'Bearer $initialToken',
      };

      _client = StompClient(
        config: StompConfig(
          url: AppConfig.wsUrl,
          stompConnectHeaders: connectHeaders,
          heartbeatIncoming: const Duration(seconds: 10),
          heartbeatOutgoing: const Duration(seconds: 10),
          reconnectDelay: const Duration(seconds: 5),
          beforeConnect: () async {
            final fresh = await _ensureFreshToken();
            if (fresh == null) {
              await disconnect();
              return;
            }
            connectHeaders['Authorization'] = 'Bearer $fresh';
          },
          onConnect: _onConnect,
          onStompError: (frame) async {
            if (kDebugMode) {
              debugPrint('[WS] STOMP error: ${frame.headers['message']}');
            }
            await disconnect();
            final refreshed = await refreshAccessToken();
            if (refreshed != null) {
              await connect(forceReconnect: true);
            }
          },
          onWebSocketError: (err) {
            if (kDebugMode) {
              debugPrint('[WS] WebSocket error (${AppConfig.wsUrl}): $err');
            }
          },
        ),
      )..activate();
    } finally {
      _connecting = false;
    }
  }

  void _onConnect(StompFrame _) {
    if (kDebugMode) {
      debugPrint('[WS] Connected to ${AppConfig.wsUrl}, subscribing to /user/queue/notifications');
    }
    if (_connectedOnce) _reconnected.add(null);
    _connectedOnce = true;
    _client?.subscribe(
      destination: '/user/queue/notifications',
      callback: (frame) {
        final rawBody = frame.body ??
            (frame.binaryBody != null ? utf8.decode(frame.binaryBody!) : null);
        if (rawBody == null || rawBody.isEmpty) return;
        try {
          final json = jsonDecode(rawBody) as Map<String, dynamic>;
          if (json['event'] != 'NOTIFICATION_CREATED') return;
          _events.add(
            RealtimeNotificationEvent(
              AppNotification.fromJson(
                Map<String, dynamic>.from(json['notification'] as Map),
              ),
              (json['unreadCount'] as num).toInt(),
            ),
          );
        } catch (err) {
          if (kDebugMode) {
            debugPrint('[WS] Failed to parse frame payload: $err');
          }
        }
      },
    );
  }

  Future<void> disconnect() async {
    final existing = _client;
    _client = null;
    _connectedOnce = false;
    existing?.deactivate();
  }

  void dispose() {
    disconnect();
    _events.close();
    _reconnected.close();
  }
}

final notificationSocketProvider = Provider<NotificationSocketClient>((ref) {
  final storage = ref.watch(authTokenStorageProvider);
  final remote = ref.watch(authRemoteDataSourceProvider);
  final client = NotificationSocketClient(
    readAccessToken: storage.readAccessToken,
    refreshAccessToken: remote.refreshAccessToken,
  );
  ref.listen(authProvider, (_, next) {
    final auth = next.value;
    final role = auth?.session?.user.role;
    final supportedRole = role == UserRole.member || role == UserRole.trainer;
    if (auth != null &&
        auth.isAuthenticated &&
        !auth.mustChangePassword &&
        supportedRole) {
      client.connect();
    } else {
      client.disconnect();
    }
  }, fireImmediately: true);
  ref.onDispose(client.dispose);
  return client;
});
