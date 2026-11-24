const byId = id => document.getElementById(id);
let generated = null;

if (byId("login-form")) {
    byId("login-form").addEventListener("submit", async event => {
        event.preventDefault();
        const response = await fetch("/api/auth/login", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify(Object.fromEntries(new FormData(event.target)))
        });
        if (response.ok) location.href = "/app.html";
        else byId("login-error").textContent = (await response.json()).message || "登录失败";
    });
}

if (byId("generate-form")) {
    byId("generate-form").addEventListener("submit", async event => {
        event.preventDefault();
        const button = byId("generate-button");
        const result = byId("result");
        const typeName = {lesson: "教案", exam: "试卷", questions: "随堂题"}[event.target.type.value] || "内容";
        button.disabled = true;
        byId("download").disabled = true;
        byId("answer-box").hidden = true;
        generated = null;
        button.textContent = typeName + "生成中……";
        result.className = "result loading";
        result.textContent = typeName + "生成中……";
        try {
            const response = await fetch("/api/generations", {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify(Object.fromEntries(new FormData(event.target)))
            });
            const data = await response.json();
            if (!response.ok) throw new Error(data.message || "生成失败");
            result.className = "result";
            result.textContent = data.questions;
            byId("answers").textContent = data.answers;
            byId("answer-box").hidden = false;
            const form = event.target;
            generated = {
                questions: data.questions,
                content: data.content,
                title: `${form.grade.value}${form.subject.value}-${form.topic.value}-${typeName}`
            };
            byId("download").disabled = false;
        } catch (error) {
            result.textContent = "生成失败：" + error.message;
        } finally {
            button.disabled = false;
            button.textContent = "开始生成";
        }
    });
}

if (byId("logout")) {
    byId("logout").addEventListener("click", async () => {
        await fetch("/api/auth/logout", {method: "POST"});
        location.href = "/";
    });
}

if (byId("download")) {
    byId("download").addEventListener("click", async () => {
        if (!generated) return;
        const button = byId("download");
        const format = byId("export-format").value;
        const teacher = byId("export-edition").value === "teacher";
        const title = `${generated.title}-${teacher ? "教师版" : "学生版"}`;
        button.disabled = true;
        button.textContent = "导出中……";
        try {
            const response = await fetch("/api/exports", {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({content: teacher ? generated.content : generated.questions, title, format})
            });
            if (!response.ok) throw new Error((await response.json()).message || "导出失败");
            const extension = {MARKDOWN: "md", HTML: "html", PDF: "pdf", DOC: "docx", EXCEL: "xlsx"}[format];
            const url = URL.createObjectURL(await response.blob());
            const link = document.createElement("a");
            link.href = url;
            link.download = `${title}.${extension}`;
            link.click();
            URL.revokeObjectURL(url);
        } catch (error) {
            alert(error.message);
        } finally {
            button.disabled = false;
            button.textContent = "下载";
        }
    });
}

if (byId("copy")) {
    byId("copy").addEventListener("click", () => generated && navigator.clipboard?.writeText(generated.content));
}
