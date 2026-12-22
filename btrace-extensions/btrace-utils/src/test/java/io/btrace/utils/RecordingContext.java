/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.btrace.utils;

import io.btrace.core.ArgsMap;
import io.btrace.core.extensions.ClientMessage;
import io.btrace.core.extensions.ExtensionContext;
import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import java.util.ArrayList;
import java.util.List;

/** Records what an extension sends and which runtime hooks it calls. */
final class RecordingContext implements ExtensionContext {
  final List<Object> sent = new ArrayList<>();
  final List<String> calls = new ArrayList<>();
  long pid = 4242;
  ArgsMap args = new ArgsMap(new String[0]);

  @Override
  public void send(String message) {
    sent.add(message);
  }

  @Override
  public void send(ClientMessage message) {
    sent.add(message);
  }

  @Override
  public ArgsMap getArgs() {
    return args;
  }

  @Override
  public String getScriptClassName() {
    return "Test";
  }

  @Override
  @Deprecated
  public PermissionSet getPermissions() {
    return PermissionSet.empty();
  }

  @Override
  @Deprecated
  public boolean hasPermission(Permission permission) {
    return true;
  }

  @Override
  public long processId() {
    return pid;
  }

  @Override
  public int speculation() {
    calls.add("speculation");
    return 7;
  }

  @Override
  public void speculate(int id) {
    calls.add("speculate " + id);
  }

  @Override
  public void commitSpeculation(int id) {
    calls.add("commit " + id);
  }

  @Override
  public void discardSpeculation(int id) {
    calls.add("discard " + id);
  }
}
