import 'dart:async';
import 'dart:convert';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gym_mobile/core/config/app_config.dart';
import 'package:gym_mobile/features/auth/data/auth_remote_data_source.dart';
import 'package:gym_mobile/features/auth/data/auth_token_storage.dart';
import 'package:gym_mobile/features/gym/data/gym_repository.dart';
import 'package:gym_mobile/features/gym/domain/gym_models.dart';
import 'package:gym_mobile/features/gym/presentation/providers/gym_providers.dart';
import 'package:gym_mobile/features/notification/data/notification_socket_client.dart';

class _FakeGymRepository extends GymRepository {
  _FakeGymRepository(this._initial)
      : super(AuthRemoteDataSource(_DummyStorage()));

  final List<AppNotification> _initial;

  @override
  Future<List<AppNotification>> notifications() async => List.of(_initial);
}

class _DummyStorage implements AuthTokenStorage {
  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

class _FakeSocketClient extends NotificationSocketClient {
  _FakeSocketClient()
      : super(
          readAccessToken: () async => null,
          refreshAccessToken: () async => null,
        );

  final _fakeEvents = StreamController<RealtimeNotificationEvent>.broadcast();
  final _fakeReconnected = StreamController<void>.broadcast();

  @override
  Stream<RealtimeNotificationEvent> get events => _fakeEvents.stream;

  @override
  Stream<void> get reconnected => _fakeReconnected.stream;

  void emit(AppNotification notification, int unreadCount) {
    _fakeEvents.add(RealtimeNotificationEvent(notification, unreadCount));
  }

  @override
  void dispose() {
    _fakeEvents.close();
    _fakeReconnected.close();
    super.dispose();
  }
}

String _makeJwtWithExp(int expSeconds) {
  final header = base64Url.encode(utf8.encode('{"alg":"HS256","typ":"JWT"}'));
  final payload = base64Url.encode(utf8.encode('{"sub":"u1","exp":$expSeconds}'));
  return '$header.$payload.sig';
}

void main() {
  test('AppConfig.wsUrl derives ws endpoint from apiBaseUrl', () {
    expect(AppConfig.wsUrl, endsWith('/ws'));
    expect(AppConfig.wsUrl.startsWith('ws://') || AppConfig.wsUrl.startsWith('wss://'), isTrue);
  });

  test('NotificationsController prepends realtime notification and deduplicates', () async {
    final existing = AppNotification.fromJson({
      'id': 'n-old',
      'title': 'Thông báo cũ',
      'content': 'Nội dung cũ',
      'read': true,
      'createdAt': '2026-11-27T10:00:00Z',
    });
    final fakeSocket = _FakeSocketClient();
    final container = ProviderContainer(
      overrides: [
        gymRepositoryProvider.overrideWithValue(_FakeGymRepository([existing])),
        notificationSocketProvider.overrideWithValue(fakeSocket),
      ],
    );
    addTearDown(() {
      fakeSocket.dispose();
      container.dispose();
    });

    final initial = await container.read(notificationsProvider.future);
    expect(initial.map((e) => e.id), ['n-old']);

    final incoming = AppNotification.fromJson({
      'id': 'n-reject',
      'title': 'Từ chối bảo lưu',
      'content': 'Yêu cầu bảo lưu bị từ chối. Lý do: Chưa đủ điều kiện',
      'read': false,
      'createdAt': '2026-11-27T16:00:00Z',
    });
    fakeSocket.emit(incoming, 1);
    fakeSocket.emit(incoming, 1); // duplicate frame must be ignored
    await Future<void>.delayed(Duration.zero);

    final updated = container.read(notificationsProvider).value!;
    expect(updated.map((e) => e.id), ['n-reject', 'n-old']);
    expect(updated.where((e) => !e.read).length, 1);
  });

  test('NotificationSocketClient refreshes expired JWT before connecting and aborts if null', () async {
    var refreshCalled = 0;
    final expiredJwt = _makeJwtWithExp(1000); // already expired
    final client = NotificationSocketClient(
      readAccessToken: () async => expiredJwt,
      refreshAccessToken: () async {
        refreshCalled++;
        return null; // simulate expired refresh token -> should abort cleanly
      },
    );
    addTearDown(client.dispose);

    await client.connect();
    expect(refreshCalled, 1);
  });
}
