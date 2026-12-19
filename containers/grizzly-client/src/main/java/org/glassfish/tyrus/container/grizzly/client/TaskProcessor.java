/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * Copyright (c) 2013, 2017 Oracle and/or its affiliates. All rights reserved.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0, which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the
 * Eclipse Public License v. 2.0 are satisfied: GNU General Public License,
 * version 2 with the GNU Classpath Exception, which is available at
 * https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 */

package org.glassfish.tyrus.container.grizzly.client;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A class responsible for processing {@link Task}. It ensures that only one task will be processed at a time, because
 * Grizzly Worker-thread IOStrategy does not wait until one message is processed before dispatching another one.
 *
 * @author Pavel Bucek
 * @author Petr Janouch
 */
public class TaskProcessor {

    private final Queue<Task> taskQueue = new ConcurrentLinkedQueue<Task>();
    private final Condition condition;
    /**
     * A lock that indicates that a thread is processing a task.
     */
    private final ReentrantLock taskLock = new ReentrantLock();

    /**
     * Constructor.
     *
     * @param condition if present, it will be called before processing each {@link Task}. When {@link
     *                  org.glassfish.tyrus.container.grizzly.client.TaskProcessor.Condition#isValid()}
     *                  returns {@code false}, processing will be terminated. If {@code null},
     *                  all tasks from the queue will be processed.
     */
    public TaskProcessor(Condition condition) {
        this.condition = condition;
    }

    /**
     * Constructor.
     * <p>
     * There is no condition that has to be checked before processing each task.
     */
    public TaskProcessor() {
        this.condition = null;
    }

    /**
     * Remove all the tasks from the task queue without executing them and notify each of them about the failure.
     * <p>
     * To be used when the tasks can never be executed, e.g. because the connection they write to has been closed.
     *
     * @param failure the reason why the tasks cannot be executed.
     */
    public void failPendingTasks(Throwable failure) {
        Task task;
        while ((task = taskQueue.poll()) != null) {
            task.fail(failure);
        }
    }

    boolean isLockedByCurrentThread() {
        return taskLock.isHeldByCurrentThread();
    }

    /**
     * Add a task to the task queue and process as much tasks from the task queue as possible.
     *
     * @param task {@link Task} that should be processed.
     */
    public void processTask(Task task) {
        taskQueue.offer(task);
        processTask();
    }

    /**
     * Process as much tasks from task queue as possible.
     */
    public void processTask() {
        while (true) {
            if (!taskLock.tryLock()) {
                // another thread will handle the queue
                return;
            }
            try {
                while (!taskQueue.isEmpty()) {
                    if (condition != null && !condition.isValid()) {
                        // blocked: the write handler will resume us
                        return;
                    }
                    final Task first = taskQueue.poll();
                    if (first != null) {
                        first.execute();
                    }
                }
            } finally {
                taskLock.unlock();
            }

            // re-check after unlock to close the race with late producers
            if (taskQueue.isEmpty()) {
                return;
            }
        }
    }

    /**
     * Generic task representation.
     */
    public abstract static class Task {
        /**
         * To be overridden.
         */
        public abstract void execute();

        /**
         * Called instead of {@link #execute()} when the task can never be executed. Does nothing by default.
         *
         * @param failure the reason why the task cannot be executed.
         */
        public void fail(Throwable failure) {
        }
    }

    /**
     * Condition used in {@link #processTask(org.glassfish.tyrus.container.grizzly.client.TaskProcessor.Task)}.
     */
    public interface Condition {

        /**
         * Check the condition.
         *
         * @return {@code true} when condition is valid, {@code false otherwise}.
         */
        public boolean isValid();
    }
}
