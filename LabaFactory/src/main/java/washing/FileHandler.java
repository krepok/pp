package washing;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.sax.SAXTransformerFactory;
import javax.xml.transform.sax.TransformerHandler;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.AttributesImpl;
import org.xml.sax.helpers.DefaultHandler;

public abstract class FileHandler {
    static final String[] XML_FIELDS = {"id", "type", "model", "capacity", "spinSpeed", "releaseDate", "price"};

    public abstract List<WashingMachine> read(String path) throws Exception;

    public abstract void write(String path, Collection<WashingMachine> items) throws Exception;

    protected List<WashingMachine> parseLines(List<String> lines) {
        List<WashingMachine> result = new ArrayList<>();
        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            try {
                result.add(WashingMachine.parse(line));
            }
            catch (IllegalArgumentException e) {
                Log.error(e.getMessage(), line);
            }
        }
        return result;
    }

    protected List<String> toLines(Collection<WashingMachine> items) {
        List<String> lines = new ArrayList<>();
        for (WashingMachine m : items) {
            lines.add(m.toLine());
        }
        return lines;
    }
}

class TxtFile extends FileHandler {
    @Override
    public List<WashingMachine> read(String path) throws Exception {
        return parseLines(Files.readAllLines(Path.of(path)));
    }

    @Override
    public void write(String path, Collection<WashingMachine> items) throws Exception {
        Files.write(Path.of(path), toLines(items));
    }
}

class XmlFile extends FileHandler {
    @Override
    public List<WashingMachine> read(String path) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(path));
        NodeList nodes = doc.getElementsByTagName("machine");
        List<String> lines = new ArrayList<>();

        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            List<String> values = new ArrayList<>();
            
            for (String name : XML_FIELDS) {
                NodeList children = element.getElementsByTagName(name);
                values.add(children.getLength() == 0 ? "" : children.item(0).getTextContent());
            }
            lines.add(String.join(";", values));
        }
        return parseLines(lines);
    }

    @Override
    public void write(String path, Collection<WashingMachine> items) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element root = doc.createElement("machines");

        doc.appendChild(root);
        for (String line : toLines(items)) {
            String[] values = line.split(";", -1);
            Element machine = doc.createElement("machine");
            root.appendChild(machine);

            for (int i = 0; i < XML_FIELDS.length; i++) {
                Element field = doc.createElement(XML_FIELDS[i]);
                field.setTextContent(values[i]);
                machine.appendChild(field);
            }
        }
        Transformer transformer = TransformerFactory.newInstance().newTransformer();
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        transformer.transform(new DOMSource(doc), new StreamResult(new File(path)));
    }
}

class SaxXmlFile extends FileHandler {
    @Override
    public List<WashingMachine> read(String path) throws Exception {
        SAXParser parser = SAXParserFactory.newInstance().newSAXParser();
        MachineHandler handler = new MachineHandler();
        parser.parse(new File(path), handler);
        return parseLines(handler.lines);
    }

    @Override
    public void write(String path, Collection<WashingMachine> items) throws Exception {
        SAXTransformerFactory factory = (SAXTransformerFactory) SAXTransformerFactory.newInstance();
        TransformerHandler handler = factory.newTransformerHandler();
        handler.getTransformer().setOutputProperty(OutputKeys.INDENT, "yes");
        handler.getTransformer().setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        handler.setResult(new StreamResult(new File(path)));

        handler.startDocument();
        handler.startElement("", "", "machines", new AttributesImpl());
        for (WashingMachine m : items) {
            String[] values = m.toLine().split(";", -1);
            handler.startElement("", "", "machine", new AttributesImpl());
            for (int i = 0; i < XML_FIELDS.length; i++) {
                handler.startElement("", "", XML_FIELDS[i], new AttributesImpl());
                handler.characters(values[i].toCharArray(), 0, values[i].length());
                handler.endElement("", "", XML_FIELDS[i]);
            }
            handler.endElement("", "", "machine");
        }
        handler.endElement("", "", "machines");
        handler.endDocument();
    }

    private static class MachineHandler extends DefaultHandler {
        private final List<String> lines = new ArrayList<>();
        private final String[] values = new String[XML_FIELDS.length];
        private final StringBuilder text = new StringBuilder();
        private boolean inMachine;
        private String field;

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            if ("machine".equals(qName)) {
                inMachine = true;
                Arrays.fill(values, "");
            } else if (inMachine) {
                field = qName;
                text.setLength(0);
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            if (inMachine && field != null) {
                text.append(ch, start, length);
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if ("machine".equals(qName)) {
                lines.add(String.join(";", values));
                inMachine = false;
            } else if (inMachine && qName.equals(field)) {
                int index = indexOf(qName);
                if (index >= 0) {
                    values[index] = text.toString();
                }
                field = null;
            }
        }

        private int indexOf(String name) {
            for (int i = 0; i < XML_FIELDS.length; i++) {
                if (XML_FIELDS[i].equals(name)) {
                    return i;
                }
            }
            return -1;
        }
    }
}

class JsonFile extends FileHandler {
    private final Gson gson = new GsonBuilder().setDateFormat("dd.MM.yyyy").setPrettyPrinting().create();

    @Override
    public List<WashingMachine> read(String path) throws Exception {
        WashingMachine[] array = gson.fromJson(Files.readString(Path.of(path)), WashingMachine[].class);
        List<String> lines = new ArrayList<>();
        
        for (WashingMachine m : array) {
            lines.add(m.toLine());
        }
        return parseLines(lines);
    }

    @Override
    public void write(String path, Collection<WashingMachine> items) throws Exception {
        Files.writeString(Path.of(path), gson.toJson(new ArrayList<>(items)));
    }
}

class EncFile extends FileHandler {
    private final String key;

    public EncFile(String key) {
        this.key = key;
    }

    @Override
    public List<WashingMachine> read(String path) throws Exception {
        String text = Crypto.decrypt(Files.readString(Path.of(path)), key);
        return parseLines(Arrays.asList(text.split("\n")));
    }

    @Override
    public void write(String path, Collection<WashingMachine> items) throws Exception {
        Files.writeString(Path.of(path), Crypto.encrypt(String.join("\n", toLines(items)), key));
    }
}