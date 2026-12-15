/*
 * Copyright © 2015 Integrated Knowledge Management (support@ikm.dev)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.ikm.komet.framework.concurrent;

import java.util.Optional;
import java.util.ServiceLoader;

import dev.ikm.tinkar.common.service.PluggableService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import org.slf4j.LoggerFactory;

public enum TaskListsProviderFinder {
    INSTANCE;

    TaskListsService service;

    TaskListsProviderFinder() {
        Class serviceClass = TaskListsService.class;
        ServiceLoader<TaskListsService> serviceLoader = PluggableService.load(serviceClass);
        Optional<TaskListsService> optionalService = serviceLoader.findFirst();
        if (optionalService.isPresent()) {
            this.service = optionalService.get();
        } else {
            // Komet's executor module provides the lists. Where it is absent (a headless test
            // running Komet's tasks), keep the same three lists here: throwing would fail every
            // TaskWrapper callback on the JavaFX thread, though the tasks themselves run.
            LoggerFactory.getLogger(TaskListsProviderFinder.class).info(
                    "No {} is provided; keeping the task lists in memory", serviceClass.getName());
            this.service = new InMemoryTaskLists();
        }
    }

    /** The task lists kept when no {@link TaskListsService} is provided. */
    private static final class InMemoryTaskLists implements TaskListsService {
        private final ObservableList<Task<?>> pendingTasks = FXCollections.observableArrayList();
        private final ObservableList<Task<?>> executingTasks = FXCollections.observableArrayList();
        private final ObservableList<Task<?>> completedTasks = FXCollections.observableArrayList();

        @Override
        public ObservableList<Task<?>> pendingTasks() {
            return pendingTasks;
        }

        @Override
        public ObservableList<Task<?>> executingTasks() {
            return executingTasks;
        }

        @Override
        public ObservableList<Task<?>> completedTasks() {
            return completedTasks;
        }
    }

    public TaskListsService get() {
        return service;
    }

}
