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
package resources;

/** Target for the type= declaration test: calls a varargs and a plain method in a loop. */
public class TypeDeclarationTarget extends TestApp {
  public static void main(String[] args) throws Exception {
    new TypeDeclarationTarget().start();
  }

  @Override
  protected void startWork() {
    while (!Thread.currentThread().isInterrupted()) {
      varargs("a", "b");
      plain("a");
      try {
        Thread.sleep(50);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
  }

  @Deprecated
  void varargs(Object... values) {}

  @Deprecated
  void plain(String value) {}

  @Override
  public void print(String msg) {
    System.out.println(msg);
    System.out.flush();
  }
}
