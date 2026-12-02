(function () {
    var COLORS = ['#FF6384', '#36A2EB', '#FFCE56', '#9FE2BF', '#40E0D0', '#FF8C00', '#32CD32', '#8A2BE2', '#FF69B4', '#20B2AA', '#6A5ACD', '#CD5C5C', '#2E8B57'];
    var latest = null;

    function formatIndianNumber(num) {
        if (num === null || num === undefined) {
            return '0';
        }
        var parts = String(num).split('.');
        var integerPart = parts[0].replace(/(\d)(?=(\d\d)+\d$)/g, '$1,');
        return integerPart + (parts.length > 1 ? '.' + parts[1] : '');
    }

    function tooltip() {
        return function () {
            var achieved = this.point.achievement;
            var progress = this.y == null ? '-' : Number(this.y).toFixed(2) + '%';
            return '<b>' + this.series.name + '</b><br>' + this.key
                + '<br>Achievement: ' + (achieved == null ? '-' : formatIndianNumber(achieved))
                + '<br>Progress: ' + progress;
        };
    }

    function selectedComponents(data) {
        var choice = document.getElementById('mpComponent').value;
        if (!choice || choice === 'all') {
            return data.components || [];
        }
        return (data.components || []).filter(function (component) {
            return component.key === choice;
        });
    }

    function points(component) {
        var percentages = component.percentage || [];
        var achievements = component.achievement || [];
        return percentages.map(function (value, index) {
            return { y: value == null ? null : Number(value), achievement: achievements[index] };
        });
    }

    function render() {
        if (!latest || !window.Highcharts) {
            return;
        }
        var components = selectedComponents(latest);
        var single = components.length === 1;
        var place = latest.stateName + (latest.districtName ? ' / ' + latest.districtName : '');
        var title = 'Monthly Progress ' + latest.financialYear + ' (' + place + ')';
        var series = components.map(function (component, index) {
            return {
                name: component.label,
                data: points(component),
                color: COLORS[index % COLORS.length]
            };
        });
        Highcharts.chart('monthlyBarChart', {
            chart: { type: 'column' },
            title: { text: title },
            xAxis: { categories: latest.months, title: { text: 'Month' } },
            yAxis: { min: 0, title: { text: 'Percentage' } },
            tooltip: { shared: false, formatter: tooltip() },
            plotOptions: {
                column: {
                    dataLabels: {
                        enabled: single,
                        formatter: function () {
                            return this.y == null ? '' : '<b>' + Number(this.y).toFixed(2) + '%</b>';
                        }
                    }
                }
            },
            series: series
        });
        Highcharts.chart('monthlyLineChart', {
            chart: { type: 'line' },
            title: { text: title },
            xAxis: { categories: latest.months, title: { text: 'Month' } },
            yAxis: { min: 0, title: { text: 'Percentage' } },
            tooltip: { shared: false, formatter: tooltip() },
            plotOptions: { line: { marker: { enabled: true } } },
            series: series
        });
    }

    function fillComponents(data) {
        var select = document.getElementById('mpComponent');
        var current = select.value || 'all';
        select.innerHTML = '<option value="all">All Components</option>';
        (data.components || []).forEach(function (component) {
            var option = document.createElement('option');
            option.value = component.key;
            option.textContent = component.label;
            select.appendChild(option);
        });
        select.value = current;
        if (select.value !== current) {
            select.value = 'all';
        }
    }

    function load() {
        var panel = document.getElementById('monthlyProgress');
        var params = { financialYear: document.getElementById('mpFinancialYear').value };
        var district = document.getElementById('mpDistrict');
        if (district && district.value) {
            params.districtId = district.value;
        }
        var url = panel.getAttribute('data-level') === 'district' ? '/district/monthly-progress' : '/state/monthly-progress';
        $.ajax({ url: url, data: params, dataType: 'json' }).done(function (data) {
            latest = data;
            var label = document.getElementById('mpDistrictLabel');
            if (label && data.districtName) {
                label.textContent = data.districtName;
            }
            fillComponents(data);
            render();
        }).fail(function () {
            console.error('Monthly progress could not be loaded.');
        });
    }

    function boot() {
        var panel = document.getElementById('monthlyProgress');
        if (!panel || !window.jQuery) {
            return;
        }
        var fy = document.getElementById('mpFinancialYear');
        var now = new Date();
        var start = now.getMonth() >= 3 ? now.getFullYear() : now.getFullYear() - 1;
        for (var year = start; year >= start - 5; year--) {
            var option = document.createElement('option');
            option.value = String(year);
            option.textContent = year + '-' + String((year + 1) % 100).padStart(2, '0');
            fy.appendChild(option);
        }
        fy.addEventListener('change', load);
        document.getElementById('mpComponent').addEventListener('change', render);
        var district = document.getElementById('mpDistrict');
        if (district) {
            district.addEventListener('change', load);
        }
        load();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }
})();
