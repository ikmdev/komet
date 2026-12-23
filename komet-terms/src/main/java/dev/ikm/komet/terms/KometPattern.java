package dev.ikm.komet.terms;

import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.terms.PatternEnumerationFacade;
import dev.ikm.tinkar.terms.EntityProxy;

import java.util.UUID;

/**
 * The Komet bindings, generated apart and committed where they are used, of the knowledge set {@code d890e06f-ec35-429a-b541-d0ead19695e2} — DO NOT EDIT.
 * A component's identity is {@code T5(setUuid, fullyQualifiedNameAtBirth)} unless the ledger
 * adopted an established one; regenerate from the ledger.
 */
public enum KometPattern implements PatternEnumerationFacade<KometPattern> {

    /**
     * An embedded prose block: text whose id-bearing k: tokens are the interchange form.
     */
    PROSE_ELEMENT_PATTERN("Prose element pattern (RichSurfaceTerms)", "89b831a1-e773-5f83-87a6-2cfc8e107fb0"),

    /**
     * Holds the ordered lines of one structured document; a new version per insert, removal or reorder, so replay walks manifest versions in time.
     */
    JOURNAL_MANIFEST_PATTERN("Journal manifest pattern (RichSurfaceTerms)", "1bdc5ac6-e4ed-5b62-ad6d-8ae10208bb00"),

    /**
     * Records whether a description is preferred or acceptable in the ECL dialect. One field: that description's acceptability for this dialect.
     */
    ECL_DIALECT_PATTERN("ECL Dialect Pattern (IkeFoundation)", "3a7cd8ef-9a3c-5987-a599-7cbf82f1ac1d"),

    /**
     * One spelling, in one expression language, of a construct, a kind or a literal: the language, the word as it is written, and its lexical role.
     */
    EXPRESSION_LANGUAGE_KEYWORD_PATTERN("Expression Language Keyword Pattern (IkeFoundation)", "1b81b8c9-feef-5936-8264-be0ab64968da"),

    /**
     * An annotation of the referenced component: its kind, the reviewed version's STAMP, the elements it covers (empty for the whole component), its text (empty when there is none), and the part of each element's text it covers (empty when it covers each whole).
     */
    ANNOTATION_PATTERN("Annotation pattern (IkeFoundation)", "ed879041-2536-54fe-82c3-cabf993a62d8"),

    /**
     * The definition of the action concept it references: the pattern each run's input takes, the pattern its result takes, and the instructions a model needs when it performs the action.
     */
    ACTION_DEFINITION_PATTERN("Action definition pattern (IkeFoundation)", "e2b99626-2ba5-5e24-a5ac-03378d63de0c"),

    /**
     * The input of an action that takes nothing but its subject, the referenced component: the kind of action performed on it.
     */
    COMPONENT_ACTION_INPUT_PATTERN("Component action input pattern (IkeFoundation)", "6fde6318-1f30-531c-8b0c-374baaf4a9e5"),

    /**
     * The input of an action that replaces the text of a document block, the referenced component, which is the block's element semantic: the kind of action performed on it and the block's new text.
     */
    DOCUMENT_BLOCK_EDIT_INPUT_PATTERN("Document block edit input pattern (IkeFoundation)", "4f7e66dc-ecad-5e59-a684-480a07be21ed"),

    /**
     * The input of an action that adds a block to a document after the referenced component, a block whose members are lines: the kind of action performed, the new block's kind, and its text, one line per line.
     */
    DOCUMENT_BLOCK_INSERTION_INPUT_PATTERN("Document block insertion input pattern (IkeFoundation)", "0c165219-451c-5597-beb8-a2d404e67742"),

    /**
     * The input of an action that writes the tree of an ANF statement: the kind of action performed and the statement's tree. Its referenced component is the statement to edit, or the document block a new statement is added to.
     */
    ANF_STATEMENT_TREE_INPUT_PATTERN("ANF statement tree input pattern (IkeFoundation)", "d500cc84-978b-543b-9011-0fefa0166507"),

    /**
     * The input of an action that writes the tree of a concept set specification: the kind of action performed and the specification's tree. Its referenced component is the specification to edit, or the concept that names the set a new specification is added to.
     */
    CONCEPT_SET_SPECIFICATION_TREE_INPUT_PATTERN("Concept set specification tree input pattern (IkeFoundation)", "0cdf0685-7e3a-5b8e-9b17-e91867221cf3"),

    /**
     * The input of an action that makes a concept set: the kind of action performed, the set's name and the tree of its specification. Its referenced component is Concept set, which the concept made is a kind of.
     */
    CONCEPT_SET_INPUT_PATTERN("Concept set input pattern (IkeFoundation)", "08f6cc61-4755-5863-9eaf-1f5cbe652a79"),

    /**
     * The input of an action that gives a concept set a further name: the kind of action performed and the name. Its referenced component is the concept that names the set.
     */
    CONCEPT_SET_NAME_INPUT_PATTERN("Concept set name input pattern (IkeFoundation)", "04271e37-6005-5780-bd40-24d04e612fde"),

    /**
     * The input of an action that promotes an ANF statement's composed topic to a complex concept: the kind of action performed on the statement, the referenced component, and the name of the complex concept it creates.
     */
    COMPLEX_CONCEPT_PROMOTION_INPUT_PATTERN("Complex concept promotion input pattern (IkeFoundation)", "3891e739-23c3-51e3-b048-580330566298"),

    /**
     * The input of an action that acts on whole groups of data, such as removing, sharing or deleting documents: the kind of action performed, and the other groups acted on with the referenced component, which is the document or other group itself.
     */
    DATA_GROUP_INPUT_PATTERN("Data group input pattern (IkeFoundation)", "8e47c5e8-9adc-510c-a368-e6b7a3530152"),

    /**
     * The input of an action that writes data of the knowledge base to a file: the kind of action performed on the referenced component, which is the data written, and where the file goes.
     */
    FILE_EXPORT_INPUT_PATTERN("File export input pattern (IkeFoundation)", "11b3bbab-e57e-527b-b5ae-7d22cb09dff2"),

    /**
     * The input of an action that reads data into the knowledge base from a file: the kind of action performed, where the file is, and whether the data replaces a copy already here. The referenced component is the module parent the data is kept under, Local module for data that never syncs with the knowledge base.
     */
    FILE_IMPORT_INPUT_PATTERN("File import input pattern (IkeFoundation)", "364689a9-a019-54ba-9628-91517795ec7c"),

    /**
     * The result of an action that writes a new version of its subject, referencing the run's input: the outcome, the STAMP of the version written (the outcome concept itself when nothing was written), and a message.
     */
    VERSION_CHANGE_RESULT_PATTERN("Version change result pattern (IkeFoundation)", "c0f13898-fa2a-5b10-aa22-cf0885144af0"),

    /**
     * One element of a structured document — a section, a block, a row, a cell, a list, an item or a turn — with its kind, level, title, verbatim parameters and ordered members; a new version only when one of these changes.
     */
    DOCUMENT_BLOCK_PATTERN("Document block pattern (IkeFoundation)", "2f269cf2-8336-5a13-b79f-db540c736f14"),

    /**
     * A document's title and topic attributes, one version per commit that changed them; absent attributes are empty.
     */
    ASCIIDOC_DOCUMENT_ATTRIBUTES_PATTERN("AsciiDoc document attributes pattern (IkeFoundation)", "42f72861-a1d4-5735-aaa1-8b82b8fdeedf"),

    /**
     * An index term on a line: the text as written and the concept it resolved to.
     */
    ASCIIDOC_INDEX_TERM_REFERENCE_PATTERN("AsciiDoc index term reference pattern (IkeFoundation)", "28ddf8f4-1b02-56e0-aa26-2f811f1742e8"),

    /**
     * A cross reference on a line: its target anchor and display text.
     */
    ASCIIDOC_CROSS_REFERENCE_PATTERN("AsciiDoc cross reference pattern (IkeFoundation)", "bc226198-6325-5ca0-8ce6-1fa99370c49a"),

    /**
     * A citation on a line: its key and the bibliography entry it resolved to.
     */
    ASCIIDOC_CITATION_PATTERN("AsciiDoc citation pattern (IkeFoundation)", "2f75c5e3-2383-50bd-9ac4-7f34d091116a"),

    /**
     * A footnote on a line.
     */
    ASCIIDOC_FOOTNOTE_PATTERN("AsciiDoc footnote pattern (IkeFoundation)", "e3f0535a-73ba-51ba-bb93-7889831e7b0b"),

    /**
     * A link on a line: its URL and display text.
     */
    ASCIIDOC_LINK_PATTERN("AsciiDoc link pattern (IkeFoundation)", "5804afa1-ceca-5f70-a5d6-f07e103781e8"),

    /**
     * An estimate mark on a line, with the note the mark carries.
     */
    ASCIIDOC_ESTIMATE_MARK_PATTERN("AsciiDoc estimate mark pattern (IkeFoundation)", "f25a57e8-73d4-54ca-bafc-c2670505d5ba"),

    /**
     * An include directive: its target and verbatim parameters.
     */
    ASCIIDOC_INCLUDE_PATTERN("AsciiDoc include pattern (IkeFoundation)", "720a7b7d-1311-524d-882d-0e73c21257bb"),

    /**
     * A conditional directive: the attribute it tests and whether it is negated.
     */
    ASCIIDOC_CONDITIONAL_PATTERN("AsciiDoc conditional pattern (IkeFoundation)", "eadab1c1-b11d-5053-891a-5cb4b04f5990"),

    /**
     * A document's git source: path and commit, one version per commit that changed the file.
     */
    GIT_SOURCE_PATTERN("Git source pattern (IkeFoundation)", "c75709ae-91d0-5647-8fe2-0477f324a0d3"),

    /**
     * The git repository of the document it references: its remote URL and the branch the document was read on. It is beside the document's git source, which gives the path and the commit.
     */
    GIT_REPOSITORY_PATTERN("Git repository pattern (IkeFoundation)", "80d50ac5-e599-5ee3-8e9e-15677bcd5cdc"),

    /**
     * On an author concept: the person responsible for the author's work, and the reason.
     */
    RESPONSIBLE_PERSON_PATTERN("Responsible person pattern (IkeFoundation)", "0491a36f-ce03-55a8-b178-eea6fd4609ca"),

    /**
     * The template every document's own vertex pattern is derived from: one field, a vertex. Nothing writes elements against the template itself; each document's pattern is written under the document's module, a file module for a document saved in a file and a local or shared module otherwise, so its vertices hold one contiguous key range and deleting the document is one range delete.
     */
    DOCUMENT_VERTEX_PATTERN("Document vertex pattern (IkeFoundation)", "443038d8-4564-532e-b325-07dc4aa419de"),

    /**
     * One clinical statement in Analysis Normal Form, held as one tree whose root is the statement, whose vertices are its context, its one circumstance and their attributes, and whose vertex identities persist across versions, so a changed attribute is a new version of one vertex. Its referenced component is the document block that holds it.
     */
    ANF_STATEMENT_PATTERN("ANF statement pattern (IkeFoundation)", "21851b91-4199-5274-8f46-416d08880543"),

    /**
     * One complex concept's specification, held as one tree whose root is the specification and whose children are its description logic definition and its expansion. Its referenced component is the complex concept it specifies.
     */
    COMPLEX_CONCEPT_PATTERN("Complex concept pattern (IkeFoundation)", "68af5e9a-01f8-5341-9d60-3b8c300a234f"),

    /**
     * One clause of a complex concept, as one tree. The component it refers to is the complex concept. It sits beside the concept's stated and inferred definitions.
     */
    COMPLEX_CONCEPT_CLAUSE_PATTERN("Complex concept clause pattern (IkeFoundation)", "5b86a0f8-0ace-5723-a08b-13ac10e88aee"),

    /**
     * One decision tree, held as one tree about the decision concept it informs: its root is the decision, its vertices are the nodes and the measures they carry, and its vertex identities persist across versions, so a revised probability or cost is a new version of one vertex, never a new tree.
     */
    DECISION_TREE_PATTERN("Decision tree pattern (IkeFoundation)", "8127cbdc-17f7-5205-ab49-796bd488579e"),

    /**
     * A concept set specification as one tree. The referenced component is the concept that names the set, one specification for each concept, and the one field is the tree, whose root is Concept set specification root. Every vertex under the root yields a concept set.
     */
    CONCEPT_SET_SPECIFICATION_PATTERN("Concept set specification pattern (IkeFoundation)", "dda72582-a7ba-5f4d-b518-ae29a9c94907"),

    /**
     * The text of the rule set it references: the text as it was written, the rules the text declares, and the version of Komet's rules API it was written for.
     */
    RULE_SOURCE_PATTERN("Rule source pattern (IkeFoundation)", "540821b7-3d76-5a62-b9b5-ba7eb6eaaf1d");

    private final EntityProxy.Pattern proxy;

    KometPattern(String fullyQualifiedName, String uuids) {
        this.proxy = EntityProxy.Pattern.make(fullyQualifiedName, uuids(uuids));
    }

    @Override
    public EntityProxy.Pattern patternForEnum() {
        return proxy;
    }

    @Override
    public PublicId publicId() {
        return proxy.publicId();
    }

    /**
     * @return the nid, resolved once and cached, as the proxy does
     */
    @Override
    public long nid() {
        return proxy.nid();
    }

    /**
     * @return the fully qualified name at birth, with no store lookup
     */
    @Override
    public String description() {
        return proxy.description();
    }

    /**
     * @return the proxy's text, so logs and debugging read as they did before enums
     */
    @Override
    public String toString() {
        return proxy.toString();
    }

    private static UUID[] uuids(String text) {
        String[] parts = text.split(",");
        UUID[] uuids = new UUID[parts.length];
        for (int i = 0; i < parts.length; i++) {
            uuids[i] = UUID.fromString(parts[i]);
        }
        return uuids;
    }
}
