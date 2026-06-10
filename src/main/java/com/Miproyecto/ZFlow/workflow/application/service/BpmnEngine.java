package com.Miproyecto.ZFlow.workflow.application.service;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class BpmnEngine {

    // ── Lane resolution ───────────────────────────────────────────────────────

    /**
     * Returns the lane name for a given activity ID, or null if the activity
     * is not inside any lane (diagram without pools/lanes).
     *
     * <p>In BPMN XML with lanes, the structure is:
     * <pre>
     * process > laneSet > lane (name="Cliente")
     *                       > flowNodeRef > Activity_1
     * </pre>
     */
    public static String getLaneForActivity(String xml, String activityId) {
        try {
            Document doc = parseXml(xml);
            NodeList lanes = doc.getElementsByTagNameNS("*", "lane");
            for (int i = 0; i < lanes.getLength(); i++) {
                Element lane = (Element) lanes.item(i);
                NodeList refs = lane.getElementsByTagNameNS("*", "flowNodeRef");
                for (int j = 0; j < refs.getLength(); j++) {
                    String ref = refs.item(j).getTextContent().trim();
                    if (ref.equals(activityId)) {
                        return lane.getAttribute("name");
                    }
                }
            }
            return null;
        } catch (Exception e) {
            log.warn("Error resolving lane for activity {}: {}", activityId, e.getMessage());
            return null;
        }
    }

    /**
     * Returns a map of lane name → list of activity IDs for all lanes in the diagram.
     * Returns an empty map if the diagram has no lanes.
     */
    public static Map<String, List<String>> getAllLanes(String xml) {
        Map<String, List<String>> result = new HashMap<>();
        try {
            Document doc = parseXml(xml);
            NodeList lanes = doc.getElementsByTagNameNS("*", "lane");
            for (int i = 0; i < lanes.getLength(); i++) {
                Element lane = (Element) lanes.item(i);
                String laneName = lane.getAttribute("name");
                if (laneName == null || laneName.isBlank()) {
                    laneName = lane.getAttribute("id");
                }
                List<String> activityIds = new ArrayList<>();
                NodeList refs = lane.getElementsByTagNameNS("*", "flowNodeRef");
                for (int j = 0; j < refs.getLength(); j++) {
                    activityIds.add(refs.item(j).getTextContent().trim());
                }
                result.put(laneName, activityIds);
            }
        } catch (Exception e) {
            log.warn("Error parsing lanes from BPMN XML: {}", e.getMessage());
        }
        return result;
    }

    // ── Flow resolution ───────────────────────────────────────────────────────

    public static String getFirstActivityId(String xml) {
        try {
            Document doc = parseXml(xml);
            XPath xpath = XPathFactory.newInstance().newXPath();
            String startEventId = (String) xpath.evaluate("//*[local-name()='startEvent']/@id", doc, XPathConstants.STRING);
            if (startEventId == null || startEventId.isEmpty()) {
                throw new IllegalArgumentException("No se encontró evento de inicio (StartEvent) en el diagrama");
            }
            String targetRef = (String) xpath.evaluate("//*[local-name()='sequenceFlow'][@sourceRef='" + startEventId + "']/@targetRef", doc, XPathConstants.STRING);
            if (targetRef == null || targetRef.isEmpty()) {
                throw new IllegalArgumentException("El evento de inicio no tiene conexiones de salida");
            }
            return targetRef;
        } catch (Exception e) {
            log.error("Error al parsear primer paso BPMN", e);
            throw new RuntimeException("Error al leer diagrama BPMN: " + e.getMessage(), e);
        }
    }

    public static String getNextActivityId(String xml, String currentActivityId, Map<String, Object> formValues) {
        try {
            Document doc = parseXml(xml);
            XPath xpath = XPathFactory.newInstance().newXPath();
            NodeList flows = (NodeList) xpath.evaluate("//*[local-name()='sequenceFlow'][@sourceRef='" + currentActivityId + "']", doc, XPathConstants.NODESET);
            if (flows.getLength() == 0) return null;

            if (flows.getLength() == 1) {
                Element flow = (Element) flows.item(0);
                return resolveTarget(doc, flow.getAttribute("targetRef"), formValues);
            }

            for (int i = 0; i < flows.getLength(); i++) {
                Element flow = (Element) flows.item(i);
                String targetRef = flow.getAttribute("targetRef");
                NodeList conditionNodes = flow.getElementsByTagNameNS("*", "conditionExpression");
                if (conditionNodes.getLength() > 0) {
                    String expression = conditionNodes.item(0).getTextContent();
                    if (evaluateCondition(expression, formValues)) {
                        return resolveTarget(doc, targetRef, formValues);
                    }
                } else {
                    return resolveTarget(doc, targetRef, formValues);
                }
            }

            Element firstFlow = (Element) flows.item(0);
            return resolveTarget(doc, firstFlow.getAttribute("targetRef"), formValues);
        } catch (Exception e) {
            log.error("Error al parsear siguiente paso BPMN", e);
            throw new RuntimeException("Error al calcular siguiente actividad BPMN", e);
        }
    }

    public static boolean isEndEvent(String xml, String nodeId) {
        try {
            Document doc = parseXml(xml);
            XPath xpath = XPathFactory.newInstance().newXPath();
            String tagName = (String) xpath.evaluate("local-name(//*[@id='" + nodeId + "'])", doc, XPathConstants.STRING);
            return "endEvent".equals(tagName);
        } catch (Exception e) {
            return false;
        }
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private static String resolveTarget(Document doc, String targetRef, Map<String, Object> formValues) throws Exception {
        XPath xpath = XPathFactory.newInstance().newXPath();
        String tagName = (String) xpath.evaluate("local-name(//*[@id='" + targetRef + "'])", doc, XPathConstants.STRING);
        if ("exclusiveGateway".equals(tagName)) {
            return getNextActivityIdFromGateway(doc, targetRef, formValues);
        }
        return targetRef;
    }

    private static String getNextActivityIdFromGateway(Document doc, String gatewayId, Map<String, Object> formValues) throws Exception {
        XPath xpath = XPathFactory.newInstance().newXPath();
        NodeList flows = (NodeList) xpath.evaluate("//*[local-name()='sequenceFlow'][@sourceRef='" + gatewayId + "']", doc, XPathConstants.NODESET);
        for (int i = 0; i < flows.getLength(); i++) {
            Element flow = (Element) flows.item(i);
            String targetRef = flow.getAttribute("targetRef");
            NodeList conditionNodes = flow.getElementsByTagNameNS("*", "conditionExpression");
            if (conditionNodes.getLength() > 0) {
                String expression = conditionNodes.item(0).getTextContent();
                if (evaluateCondition(expression, formValues)) {
                    return resolveTarget(doc, targetRef, formValues);
                }
            }
        }
        if (flows.getLength() > 0) {
            Element firstFlow = (Element) flows.item(0);
            return resolveTarget(doc, firstFlow.getAttribute("targetRef"), formValues);
        }
        return null;
    }

    private static boolean evaluateCondition(String expression, Map<String, Object> formValues) {
        try {
            String cleaned = expression.replace("${", "").replace("}", "").trim();
            if (formValues != null) {
                for (String key : formValues.keySet()) {
                    cleaned = cleaned.replaceAll("\\b" + key + "\\b", "#" + key);
                }
            }
            ExpressionParser parser = new SpelExpressionParser();
            StandardEvaluationContext context = new StandardEvaluationContext();
            if (formValues != null) {
                formValues.forEach(context::setVariable);
            }
            Boolean val = parser.parseExpression(cleaned).getValue(context, Boolean.class);
            return val != null && val;
        } catch (Exception e) {
            log.warn("Error evaluando condición SpEL: " + expression, e);
            return false;
        }
    }

    public static boolean isParallelGateway(String xml, String nodeId) {
        try {
            Document doc = parseXml(xml);
            XPath xpath = XPathFactory.newInstance().newXPath();
            String tagName = (String) xpath.evaluate("local-name(//*[@id='" + nodeId + "'])", doc, XPathConstants.STRING);
            return "parallelGateway".equals(tagName);
        } catch (Exception e) {
            return false;
        }
    }

    public static List<String> getGatewayOutgoingTargets(String xml, String gatewayId) {
        List<String> targets = new ArrayList<>();
        try {
            Document doc = parseXml(xml);
            XPath xpath = XPathFactory.newInstance().newXPath();
            NodeList flows = (NodeList) xpath.evaluate("//*[local-name()='sequenceFlow'][@sourceRef='" + gatewayId + "']", doc, XPathConstants.NODESET);
            for (int i = 0; i < flows.getLength(); i++) {
                Element flow = (Element) flows.item(i);
                targets.add(flow.getAttribute("targetRef"));
            }
        } catch (Exception e) {
            log.error("Error al obtener salidas del gateway {}", gatewayId, e);
        }
        return targets;
    }

    public static List<String> getGatewayIncomingSources(String xml, String gatewayId) {
        List<String> sources = new ArrayList<>();
        try {
            Document doc = parseXml(xml);
            XPath xpath = XPathFactory.newInstance().newXPath();
            NodeList flows = (NodeList) xpath.evaluate("//*[local-name()='sequenceFlow'][@targetRef='" + gatewayId + "']", doc, XPathConstants.NODESET);
            for (int i = 0; i < flows.getLength(); i++) {
                Element flow = (Element) flows.item(i);
                sources.add(flow.getAttribute("sourceRef"));
            }
        } catch (Exception e) {
            log.error("Error al obtener entradas del gateway {}", gatewayId, e);
        }
        return sources;
    }

    private static Document parseXml(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    }
}
