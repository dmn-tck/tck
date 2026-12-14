/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.omg.dmn.tck.runner.quantumbpm;

import org.omg.dmn.tck.marshaller._20160719.ValueType;

import javax.xml.bind.JAXBElement;
import javax.xml.datatype.Duration;
import javax.xml.datatype.XMLGregorianCalendar;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses TCK values into the JSON shapes the QuantumBPM API takes and returns:
 * null, BigDecimal, Boolean, String, List and Map. Dates, times and durations
 * travel as their ISO 8601 strings.
 */
public final class TckValueParser {

    private TckValueParser() {
    }

    public static Object parse(ValueType valueType) {
        if (valueType == null) {
            return null;
        }

        JAXBElement<ValueType.List> listElement = valueType.getList();
        if (listElement != null && listElement.getValue() != null) {
            List<Object> items = new ArrayList<>();
            for (ValueType item : listElement.getValue().getItem()) {
                items.add(parse(item));
            }
            return items;
        }

        List<ValueType.Component> components = valueType.getComponent();
        if (components != null && !components.isEmpty()) {
            Map<String, Object> context = new LinkedHashMap<>();
            for (ValueType.Component component : components) {
                context.put(component.getName(), parse(component));
            }
            return context;
        }

        JAXBElement<Object> valueElement = valueType.getValue();
        if (valueElement == null || valueElement.isNil()) {
            return null;
        }
        return parseSimpleValue(valueElement.getValue());
    }

    private static Object parseSimpleValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof XMLGregorianCalendar cal) {
            return cal.toXMLFormat();
        }
        if (value instanceof Duration duration) {
            return duration.toString();
        }
        if (value instanceof BigDecimal number) {
            return number;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text) {
            return parseText(text);
        }
        return value.toString();
    }

    private static Object parseText(String text) {
        // an untyped value: "true" and "false" are booleans, anything else is
        // a string with its whitespace kept
        String trimmed = text.trim();
        if ("true".equalsIgnoreCase(trimmed)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(trimmed)) {
            return Boolean.FALSE;
        }
        return text;
    }
}
