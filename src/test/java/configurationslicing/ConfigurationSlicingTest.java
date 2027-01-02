package configurationslicing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.model.FreeStyleProject;
import hudson.model.ListView;
import jenkins.model.Jenkins;
import org.htmlunit.FailingHttpStatusCodeException;
import org.htmlunit.html.HtmlForm;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.MockAuthorizationStrategy;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class ConfigurationSlicingTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        j = rule;
    }

    @Test
    void ensureManagementLinkRequiresAdministerPermission() throws Exception {
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        j.jenkins.setAuthorizationStrategy(new MockAuthorizationStrategy()
                .grant(Jenkins.READ)
                .everywhere()
                .toAuthenticated()
                .grant(Jenkins.ADMINISTER)
                .everywhere()
                .to("root"));

        FailingHttpStatusCodeException ex = assertThrows(
                FailingHttpStatusCodeException.class,
                () -> j.createWebClient().login("user").goTo("slicing"));
        assertEquals(403, ex.getStatusCode());

        j.createWebClient().login("root").goTo("slicing");
    }

    @Test
    void overviewUsesManageJenkinsLayout() throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient()) {
            HtmlPage page = wc.goTo("manage/slicing/");

            assertManageJenkinsLayout(page, "Configuration Slicing");
            assertNotNull(page.querySelector("#main-panel a[href='jobdisabledbool']"));
        }
    }

    @Test
    void slicerPageSavesChangesForTheSelectedView() throws Exception {
        FreeStyleProject inView = j.createFreeStyleProject("in-view");
        FreeStyleProject other = j.createFreeStyleProject("other");
        ListView view = new ListView("Team A & B");
        j.jenkins.addView(view);
        view.add(inView);

        try (JenkinsRule.WebClient wc = j.createWebClient()) {
            HtmlPage page = wc.goTo("manage/slicing/jobdisabledbool/");
            assertManageJenkinsLayout(page, "Job Disabled Build Slicer (bool)");

            String viewPath = "manage/slicing/jobdisabledbool/view?view=Team+A+%26+B";
            assertTrue(page.getWebResponse().getContentAsString().contains(viewPath), "the view should be in the menu");

            page = wc.goTo(viewPath);
            assertManageJenkinsLayout(page, "Job Disabled Build Slicer (bool) > Team A & B");
            HtmlForm form = page.getFormByName("sliceconfig");
            assertEquals(1, form.getInputsByName("my.itemname").size());
            form.getInputByName("my.checked").setChecked(true);
            j.submit(form);
        }

        assertTrue(inView.isDisabled());
        assertFalse(other.isDisabled());
    }

    private static void assertManageJenkinsLayout(HtmlPage page, String heading) {
        assertEquals(
                heading,
                page.querySelector("#main-panel .jenkins-app-bar h1")
                        .getTextContent()
                        .trim());
        assertNull(page.querySelector("#side-panel a[href$='/manage/slicing']"), "old side panel");
    }
}
