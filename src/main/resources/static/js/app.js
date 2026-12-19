
const API_BASE = "/api";

// Common API request handler
async function apiRequest(url, options = {}) {
    const response = await fetch(API_BASE + url, {
        ...options,
        headers: {
            "Content-Type": "application/json",
            ...(options.headers || {})
        }
    });

    const text = await response.text();

    let data = null;

    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = text;
        }
    }

    if (!response.ok) {
        const message =
            data?.message ||
            data?.error ||
            (typeof data === "string" ? data : null) ||
            `Request failed with status ${response.status}`;

        throw new Error(message);
    }

    return data;
}

// Safely display text returned by the backend
function escapeHTML(value) {
    return String(value ?? "").replace(/[&<>"']/g, character => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#039;"
    })[character]);
}

// Format currency
function formatCurrency(amount) {
    return new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR"
    }).format(Number(amount || 0));
}

// Show transaction messages
function showMessage(message, type = "success") {
    const element = document.getElementById("transactionMessage");

    element.textContent = message;
    element.className = `message ${type}`;
}

// Load customers
async function loadCustomers() {
    const customers = await apiRequest("/customers");

    const table = document.getElementById("customerTableBody");

    table.innerHTML = customers.map(customer => `
        <tr>
            <td>${escapeHTML(customer.id)}</td>
            <td>${escapeHTML(customer.fullName)}</td>
            <td>${escapeHTML(customer.email)}</td>
            <td>${escapeHTML(customer.phoneNumber || "-")}</td>
        </tr>
    `).join("");

    document.getElementById("totalCustomers").textContent =
        customers.length;
}

// Load accounts
async function loadAccounts() {
    const customers = await apiRequest("/customers");

    const accounts = await Promise.all(
        customers.map(customer =>
            apiRequest(`/accounts/customer/${customer.id}`)
        )
    );

    const allAccounts = accounts.flat();

    const table = document.getElementById("accountTableBody");

    table.innerHTML = allAccounts.map(account => `
        <tr>
            <td>${escapeHTML(account.accountNumber)}</td>
            <td>${escapeHTML(account.customerName)}</td>
            <td>${escapeHTML(account.accountType)}</td>
            <td>${formatCurrency(account.balance)}</td>
        </tr>
    `).join("");

    document.getElementById("totalAccounts").textContent =
        allAccounts.length;

    const totalBalance = allAccounts.reduce(
        (total, account) => total + Number(account.balance || 0),
        0
    );

    document.getElementById("totalBalance").textContent =
        formatCurrency(totalBalance);
}

// Create customer
document.getElementById("customerForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const button = event.submitter;
        button.disabled = true;

        try {
            const customer = {
                fullName: document.getElementById("fullName").value.trim(),
                email: document.getElementById("email").value.trim(),
                phoneNumber:
                    document.getElementById("phoneNumber").value.trim()
            };

            await apiRequest("/customers", {
                method: "POST",
                body: JSON.stringify(customer)
            });

            event.target.reset();

            alert("Customer created successfully!");

            await refreshData();

        } catch (error) {
            alert(error.message);
        } finally {
            button.disabled = false;
        }
    }
);

// Create bank account
document.getElementById("accountForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const button = event.submitter;
        button.disabled = true;

        try {
            const account = {
                customerId: Number(
                    document.getElementById("customerId").value
                ),
                accountType:
                    document.getElementById("accountType").value
            };

            const result = await apiRequest("/accounts", {
                method: "POST",
                body: JSON.stringify(account)
            });

            event.target.reset();

            alert(
                `Account created successfully!\nAccount Number: ${result.accountNumber}`
            );

            await refreshData();

        } catch (error) {
            alert(error.message);
        } finally {
            button.disabled = false;
        }
    }
);

// Generate a unique idempotency key for each new transaction
function generateIdempotencyKey() {
    return crypto.randomUUID();
}

// Submit transaction
async function submitTransaction(endpoint, requestBody) {
    const idempotencyKey = generateIdempotencyKey();

    return await apiRequest(`/transactions/${endpoint}`, {
        method: "POST",
        headers: {
            "Idempotency-Key": idempotencyKey
        },
        body: JSON.stringify(requestBody)
    });
}

// Deposit
document.getElementById("depositForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const button = event.submitter;
        button.disabled = true;

        try {
            const request = {
                accountNumber:
                    document.getElementById("depositAccount").value.trim(),
                amount: Number(
                    document.getElementById("depositAmount").value
                ),
                description:
                    document.getElementById("depositDescription").value.trim()
            };

            const result = await submitTransaction("deposit", request);

            event.target.reset();

            showMessage(
                `Deposit successful! Reference: ${result.transactionReference}`
            );

            await refreshData();

        } catch (error) {
            showMessage(error.message, "error");
        } finally {
            button.disabled = false;
        }
    }
);

// Withdrawal
document.getElementById("withdrawForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const button = event.submitter;
        button.disabled = true;

        try {
            const request = {
                accountNumber:
                    document.getElementById("withdrawAccount").value.trim(),
                amount: Number(
                    document.getElementById("withdrawAmount").value
                ),
                description:
                    document.getElementById("withdrawDescription").value.trim()
            };

            const result = await submitTransaction("withdraw", request);

            event.target.reset();

            showMessage(
                `Withdrawal successful! Reference: ${result.transactionReference}`
            );

            await refreshData();

        } catch (error) {
            showMessage(error.message, "error");
        } finally {
            button.disabled = false;
        }
    }
);

// Transfer
document.getElementById("transferForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const button = event.submitter;
        button.disabled = true;

        try {
            const request = {
                sourceAccountNumber:
                    document.getElementById("sourceAccount").value.trim(),
                destinationAccountNumber:
                    document.getElementById("destinationAccount").value.trim(),
                amount: Number(
                    document.getElementById("transferAmount").value
                ),
                description:
                    document.getElementById("transferDescription").value.trim()
            };

            const result = await submitTransaction("transfer", request);

            event.target.reset();

            showMessage(
                `Transfer successful! Reference: ${result.transactionReference}`
            );

            await refreshData();

        } catch (error) {
            showMessage(error.message, "error");
        } finally {
            button.disabled = false;
        }
    }
);

// Load transaction history
document.getElementById("historyForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const button = event.submitter;
        button.disabled = true;

        try {
            const accountNumber =
                document.getElementById("historyAccount").value.trim();

            const history = await apiRequest(
                `/transactions/account/${encodeURIComponent(accountNumber)}/history`
            );

            const table = document.getElementById("historyTableBody");

            if (!history.length) {
                table.innerHTML = `
                    <tr>
                        <td colspan="7">No transactions found.</td>
                    </tr>
                `;
                return;
            }

            table.innerHTML = history.map(transaction => `
                <tr>
                    <td>${escapeHTML(transaction.transactionReference)}</td>
                    <td>${escapeHTML(transaction.transactionType)}</td>
                    <td>${formatCurrency(transaction.amount)}</td>
                    <td>${escapeHTML(transaction.status)}</td>
                    <td>${escapeHTML(transaction.sourceAccountNumber || "-")}</td>
                    <td>${escapeHTML(transaction.destinationAccountNumber || "-")}</td>
                    <td>${escapeHTML(
                        transaction.createdAt
                            ? new Date(transaction.createdAt).toLocaleString("en-IN")
                            : "-"
                    )}</td>
                </tr>
            `).join("");

        } catch (error) {
            showMessage(error.message, "error");
        } finally {
            button.disabled = false;
        }
    }
);

// Refresh dashboard data
async function refreshData() {
    await loadCustomers();
    await loadAccounts();
}

// Initial dashboard loading
async function initializeDashboard() {
    try {
        await refreshData();
    } catch (error) {
        console.error("Dashboard loading failed:", error);
        alert("Unable to load dashboard data. Check whether the backend is running.");
    }
}

initializeDashboard();
