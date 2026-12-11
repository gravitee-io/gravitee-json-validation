/*
 * Copyright © 2015 The Gravitee team (http://gravitee.io)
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
package io.gravitee.json.validation;

import com.networknt.schema.SchemaException;
import com.networknt.schema.regex.RegularExpression;
import com.networknt.schema.regex.RegularExpressionFactory;
import com.networknt.schema.regex.RegularExpressions;
import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Compiles {@code pattern} and {@code patternProperties} as networknt's JDK factory does, but stops a match that runs
 * longer than a time limit. Schemas may come from uploaded plugins: a pattern such as {@code ^(a|aa){1,40}$} backtracks
 * for minutes on a short value, and no static check tells every such pattern from a safe one.
 */
final class TimeLimitedRegularExpressionFactory implements RegularExpressionFactory {

    static final Duration DEFAULT_TIME_LIMIT = Duration.ofSeconds(1);

    private final long timeLimitNanos;

    TimeLimitedRegularExpressionFactory(Duration timeLimit) {
        this.timeLimitNanos = timeLimit.toNanos();
    }

    @Override
    public RegularExpression getRegularExpression(String regex) {
        Pattern pattern = Pattern.compile(
            RegularExpressions.replaceLongformCharacterProperties(RegularExpressions.replaceDollarAnchors(regex))
        );
        return value -> {
            try {
                return pattern.matcher(new DeadlineCharSequence(value, System.nanoTime() + timeLimitNanos)).find();
            } catch (DeadlineExceeded e) {
                throw new SchemaException(
                    "The pattern " + regex + " took longer than " + Duration.ofNanos(timeLimitNanos).toMillis() + " ms to match a value"
                );
            }
        };
    }

    /** The matcher reads its input through {@link #charAt}, from where an overlong match is interrupted. */
    private static final class DeadlineCharSequence implements CharSequence {

        /** Reading the clock on every character would slow every match down: once per this many reads is enough. */
        private static final int READS_PER_CLOCK_CHECK = 1024;

        private final String value;
        private final long deadline;
        private int readsUntilCheck = READS_PER_CLOCK_CHECK;

        private DeadlineCharSequence(String value, long deadline) {
            this.value = value;
            this.deadline = deadline;
        }

        @Override
        public char charAt(int index) {
            if (--readsUntilCheck == 0) {
                readsUntilCheck = READS_PER_CLOCK_CHECK;
                if (System.nanoTime() - deadline > 0) {
                    throw new DeadlineExceeded();
                }
            }
            return value.charAt(index);
        }

        @Override
        public int length() {
            return value.length();
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return value.subSequence(start, end);
        }

        @Override
        public String toString() {
            return value;
        }
    }

    private static final class DeadlineExceeded extends RuntimeException {

        private DeadlineExceeded() {
            super(null, null, false, false);
        }
    }
}
